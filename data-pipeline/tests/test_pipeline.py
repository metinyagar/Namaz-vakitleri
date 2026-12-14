"""Unit tests for Namaz Vakti Stage 1 data pipeline (quota ledger, validator, secret redaction)."""

from __future__ import annotations

import calendar
import io
import json
import logging
import sys
import tempfile
import unittest
import urllib.error
from datetime import date, datetime, timedelta, timezone
from pathlib import Path

SRC_DIR = Path(__file__).resolve().parents[1] / "src"
sys.path.insert(0, str(SRC_DIR))

from diyanet_client import DiyanetApiError, DiyanetAwqatClient, SecretRedactingFilter  # noqa: E402
from quota_ledger import QuotaExceededError, QuotaLedger  # noqa: E402
from validator import (  # noqa: E402
    ValidationError,
    compute_days_sha256,
    validate_city_year_payload,
    validate_output_directory,
    validate_places_payload,
    write_validated_json,
)


def make_valid_year_days(year: int) -> list[dict]:
    total = 366 if calendar.isleap(year) else 365
    start = date(year, 1, 1)
    days = []
    for offset in range(total):
        current = start + timedelta(days=offset)
        days.append(
            {
                "date": current.isoformat(),
                "hijriDate": f"{(offset % 29) + 1} Ramazan 1448",
                "hijriDay": (offset % 29) + 1,
                "hijriMonth": 9,
                "hijriYear": 1448,
                "imsak": "05:12",
                "gunes": "06:42",
                "ogle": "13:08",
                "ikindi": "16:28",
                "aksam": "19:22",
                "yatsi": "20:48",
                "qiblaTime": "11:45",
                "astronomicalSunrise": None,
                "astronomicalSunset": None,
            }
        )
    return days


def make_valid_city_payload(year: int = 2026, city_id: int = 9541) -> dict:
    days = make_valid_year_days(year)
    return {
        "schemaVersion": 1,
        "source": "diyanet_awqat_salah",
        "cityId": city_id,
        "cityName": "İstanbul",
        "stateName": "İstanbul",
        "year": year,
        "timezone": "Europe/Istanbul",
        "generatedAtUtc": "2026-12-14T00:00:00Z",
        "sha256": compute_days_sha256(days),
        "days": days,
    }


class QuotaLedgerTests(unittest.TestCase):
    def test_write_ahead_counts_failed_requests_and_blocks_at_limit(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            ledger_path = Path(tmp) / "quota_ledger.json"
            fixed_now = lambda: datetime(2026, 12, 14, 10, 0, tzinfo=timezone.utc)
            ledger = QuotaLedger(ledger_path, default_limit=2, daterange_limit=2, now_provider=fixed_now)

            ledger.reserve_request("prayer_time_date_range", "9541:2026")
            ledger.record_outcome("prayer_time_date_range", "9541:2026", succeeded=False)

            ledger.reserve_request("prayer_time_date_range", "9541:2026")
            ledger.record_outcome("prayer_time_date_range", "9541:2026", succeeded=True)

            self.assertEqual(ledger.get_usage("prayer_time_date_range", "9541:2026"), 2)

            # Reload from disk to ensure persistence across workflow runs
            reloaded = QuotaLedger(ledger_path, default_limit=2, daterange_limit=2, now_provider=fixed_now)
            with self.assertRaises(QuotaExceededError):
                reloaded.reserve_request("prayer_time_date_range", "9541:2026")


class ValidatorTests(unittest.TestCase):
    def test_valid_regular_and_leap_year_pass(self) -> None:
        validate_city_year_payload(make_valid_city_payload(2026))
        validate_city_year_payload(make_valid_city_payload(2028))

    def test_missing_day_rejected(self) -> None:
        payload = make_valid_city_payload(2026)
        payload["days"].pop(100)
        payload["sha256"] = compute_days_sha256(payload["days"])
        with self.assertRaises(ValidationError):
            validate_city_year_payload(payload)

    def test_out_of_order_prayer_time_rejected(self) -> None:
        payload = make_valid_city_payload(2026)
        payload["days"][10]["ogle"] = "16:30"
        payload["days"][10]["ikindi"] = "16:28"
        payload["sha256"] = compute_days_sha256(payload["days"])
        with self.assertRaises(ValidationError) as ctx:
            validate_city_year_payload(payload)
        self.assertIn("vakit sırası hatalı", str(ctx.exception))

    def test_atomic_write_preserves_existing_valid_file_on_failure(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            target = Path(tmp) / "times" / "2026" / "9541.json"
            good_payload = make_valid_city_payload(2026)
            write_validated_json(target, good_payload, validate_city_year_payload)
            original_bytes = target.read_bytes()

            bad_payload = make_valid_city_payload(2026)
            bad_payload["days"][0]["imsak"] = "07:00"  # > gunes 06:42
            bad_payload["sha256"] = compute_days_sha256(bad_payload["days"])

            with self.assertRaises(ValidationError):
                write_validated_json(target, bad_payload, validate_city_year_payload)

            self.assertEqual(target.read_bytes(), original_bytes)

    def test_validate_output_directory_end_to_end(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            places = {
                "schemaVersion": 1,
                "source": "diyanet_awqat_salah",
                "countryId": 2,
                "countryName": "TÜRKİYE",
                "generatedAtUtc": "2026-12-14T00:00:00Z",
                "states": [
                    {
                        "stateId": 539,
                        "name": "İstanbul",
                        "cities": [
                            {
                                "cityId": 9541,
                                "stateId": 539,
                                "name": "İstanbul",
                                "normalizedName": "istanbul",
                                "latitude": 41.0082,
                                "longitude": 28.9784,
                            }
                        ],
                    }
                ],
            }
            write_validated_json(root / "places" / "tr.json", places, validate_places_payload)
            write_validated_json(
                root / "times" / "2026" / "9541.json",
                make_valid_city_payload(2026, 9541),
                validate_city_year_payload,
            )
            summary = validate_output_directory(root)
            self.assertEqual(summary.city_year_files, 1)


class SecretRedactionTests(unittest.TestCase):
    def test_tokens_and_passwords_never_leak_to_logs_or_errors(self) -> None:
        secret_pw = "SuperSecretPass_9988!"
        fake_jwt = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ0ZXN0In0.signaturepart123"

        redactor = SecretRedactingFilter([secret_pw])
        redactor.add_secret(fake_jwt)
        cleaned = redactor.redact(f"Authorization: Bearer {fake_jwt} password={secret_pw}")
        self.assertNotIn(secret_pw, cleaned)
        self.assertNotIn(fake_jwt, cleaned)

    def test_failed_http_request_still_counts_in_ledger(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            ledger = QuotaLedger(Path(tmp) / "ledger.json", default_limit=5)
            log_stream = io.StringIO()
            logger = logging.getLogger("test.redaction")
            logger.setLevel(logging.INFO)
            handler = logging.StreamHandler(log_stream)
            logger.addHandler(handler)

            def failing_transport(request, timeout=30):
                raise urllib.error.URLError("simulated network failure for SuperSecretPass_9988!")

            client = DiyanetAwqatClient(
                "user@example.org",
                "SuperSecretPass_9988!",
                ledger,
                logger=logger,
                transport=failing_transport,
            )
            with self.assertRaises(DiyanetApiError) as ctx:
                client.login()

            self.assertNotIn("SuperSecretPass_9988!", str(ctx.exception))
            self.assertNotIn("SuperSecretPass_9988!", log_stream.getvalue())
            self.assertEqual(ledger.get_usage("auth_login", "session"), 1)


if __name__ == "__main__":
    unittest.main()
