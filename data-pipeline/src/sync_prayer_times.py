#!/usr/bin/env python3
"""CLI orchestrator for Namaz Vakti static JSON generation & validation.

Subcommands / modes:
  --inspect-schema            Inspect live API response field structure (no token leakage)
  --sync-places               Download and validate Turkey states/cities into places/tr.json
  --sync-year YEAR            Download and validate annual city times, Eid times, religious days
  --validate-dir DIR          Offline validate all generated JSON files in DIR

Environment variables required only for live sync/inspect:
  DIYANET_USERNAME
  DIYANET_PASSWORD
"""

from __future__ import annotations

import argparse
import json
import logging
import os
import re
import sys
from datetime import datetime, timezone
from pathlib import Path
from typing import Any, Dict, List, Optional, Sequence

from diyanet_client import DiyanetAwqatClient, _pick_case_insensitive, summarize_schema
from quota_ledger import QuotaExceededError, QuotaLedger
from validator import (
    compute_days_sha256,
    compute_file_sha256,
    validate_city_year_payload,
    validate_eid_payload,
    validate_manifest_payload,
    validate_output_directory,
    validate_places_payload,
    validate_religious_days_payload,
    write_validated_json,
)

LOGGER = logging.getLogger("namaz_vakti.sync")

TR_NORMALIZE_MAP = str.maketrans(
    {
        "Ç": "c",
        "ç": "c",
        "Ğ": "g",
        "ğ": "g",
        "İ": "i",
        "I": "i",
        "ı": "i",
        "Ö": "o",
        "ö": "o",
        "Ş": "s",
        "ş": "s",
        "Ü": "u",
        "ü": "u",
    }
)


def utc_now_iso() -> str:
    return datetime.now(timezone.utc).replace(microsecond=0).isoformat().replace("+00:00", "Z")


def normalize_turkish(text: str) -> str:
    return re.sub(r"\s+", " ", text.translate(TR_NORMALIZE_MAP).lower().strip())


def normalize_iso_date(raw: Any) -> str:
    if not isinstance(raw, str) or not raw.strip():
        raise ValueError(f"Tarih alanı eksik: {raw!r}")
    text = raw.strip()
    if len(text) >= 10 and text[4] == "-" and text[7] == "-":
        return text[:10]
    match = re.match(r"^(\d{2})\.(\d{2})\.(\d{4})$", text)
    if match:
        return f"{match.group(3)}-{match.group(2)}-{match.group(1)}"
    raise ValueError(f"Desteklenmeyen tarih biçimi: {raw!r}")


def normalize_hhmm(raw: Any) -> str:
    if not isinstance(raw, str) or not raw.strip():
        raise ValueError(f"Saat alanı eksik: {raw!r}")
    text = raw.strip()
    if len(text) >= 5 and text[2] == ":":
        return text[:5]
    raise ValueError(f"Desteklenmeyen saat biçimi: {raw!r}")


def map_prayer_day(raw_day: Dict[str, Any]) -> Dict[str, Any]:
    """Map Awqat Salah day record to Namaz Vakti v1 schema without fabricating fields."""
    date_raw = _pick_case_insensitive(
        raw_day, ("gregorianDateShortIso8601", "gregorianDateShort", "date", "miladiTarih")
    )
    hijri_raw = _pick_case_insensitive(
        raw_day, ("hijriDateLong", "hijriDateShort", "hicriTarih")
    )
    imsak_raw = _pick_case_insensitive(raw_day, ("fajr", "imsak"))
    gunes_raw = _pick_case_insensitive(raw_day, ("sunrise", "gunes"))
    ogle_raw = _pick_case_insensitive(raw_day, ("dhuhr", "ogle"))
    ikindi_raw = _pick_case_insensitive(raw_day, ("asr", "ikindi"))
    aksam_raw = _pick_case_insensitive(raw_day, ("maghrib", "aksam"))
    yatsi_raw = _pick_case_insensitive(raw_day, ("isha", "yatsi"))

    qibla_time = _pick_case_insensitive(raw_day, ("qiblaTime", "kibleSaati"))
    astro_sunrise = _pick_case_insensitive(raw_day, ("astronomicalSunrise",))
    astro_sunset = _pick_case_insensitive(raw_day, ("astronomicalSunset",))

    hijri_day = None
    hijri_month = None
    hijri_year = None
    hijri_short = _pick_case_insensitive(raw_day, ("hijriDateShort",))
    if isinstance(hijri_short, str):
        parts = re.match(r"^(\d{1,2})\.(\d{1,2})\.(\d{4})$", hijri_short.strip())
        if parts:
            hijri_day = int(parts.group(1))
            hijri_month = int(parts.group(2))
            hijri_year = int(parts.group(3))

    return {
        "date": normalize_iso_date(date_raw),
        "hijriDate": str(hijri_raw).strip() if hijri_raw is not None else "",
        "hijriDay": hijri_day,
        "hijriMonth": hijri_month,
        "hijriYear": hijri_year,
        "imsak": normalize_hhmm(imsak_raw),
        "gunes": normalize_hhmm(gunes_raw),
        "ogle": normalize_hhmm(ogle_raw),
        "ikindi": normalize_hhmm(ikindi_raw),
        "aksam": normalize_hhmm(aksam_raw),
        "yatsi": normalize_hhmm(yatsi_raw),
        "qiblaTime": normalize_hhmm(qibla_time) if isinstance(qibla_time, str) and len(qibla_time) >= 5 else None,
        "astronomicalSunrise": normalize_hhmm(astro_sunrise) if isinstance(astro_sunrise, str) and len(astro_sunrise) >= 5 else None,
        "astronomicalSunset": normalize_hhmm(astro_sunset) if isinstance(astro_sunset, str) and len(astro_sunset) >= 5 else None,
    }


def classify_religious_day(name: str) -> str:
    lowered = normalize_turkish(name)
    if "kandil" in lowered or "kadir" in lowered or "mirac" in lowered or "berat" in lowered or "regaib" in lowered or "mevlid" in lowered:
        return "kandil"
    if "bayram" in lowered or "arefe" in lowered:
        return "bayram"
    if "ramazan" in lowered or "uc aylar" in lowered:
        return "ramazan"
    return "diger"


def find_turkey_country_id(countries: Sequence[Dict[str, Any]]) -> int:
    for item in countries:
        name = str(_pick_case_insensitive(item, ("name", "code")) or "")
        code = str(_pick_case_insensitive(item, ("code",)) or "")
        norm = normalize_turkish(name)
        if code.upper() == "TR" or norm in {"turkiye", "turkey"}:
            cid = _pick_case_insensitive(item, ("id", "countryId"))
            if cid is not None:
                return int(cid)
    raise RuntimeError("Ülkeler listesinde Türkiye (TR) bulunamadı.")


def sync_places(client: DiyanetAwqatClient, output_dir: Path) -> Dict[str, Any]:
    countries = client.get_countries()
    turkey_id = find_turkey_country_id(countries)
    states_raw = client.get_states(turkey_id)

    states_out: List[Dict[str, Any]] = []
    for st in states_raw:
        sid = int(_pick_case_insensitive(st, ("id", "stateId")))
        sname = str(_pick_case_insensitive(st, ("name",))).strip()
        cities_raw = client.get_cities(sid)
        cities_out: List[Dict[str, Any]] = []
        for city in cities_raw:
            cid = int(_pick_case_insensitive(city, ("id", "cityId")))
            cname = str(_pick_case_insensitive(city, ("name",))).strip()
            lat = _pick_case_insensitive(city, ("latitude", "lat"))
            lng = _pick_case_insensitive(city, ("longitude", "lng", "lon"))
            cities_out.append(
                {
                    "cityId": cid,
                    "stateId": sid,
                    "name": cname,
                    "normalizedName": normalize_turkish(cname),
                    "latitude": float(lat) if lat is not None else None,
                    "longitude": float(lng) if lng is not None else None,
                }
            )
        cities_out.sort(key=lambda c: c["normalizedName"])
        states_out.append({"stateId": sid, "name": sname, "cities": cities_out})

    states_out.sort(key=lambda s: normalize_turkish(s["name"]))
    payload = {
        "schemaVersion": 1,
        "source": "diyanet_awqat_salah",
        "countryId": turkey_id,
        "countryName": "TÜRKİYE",
        "generatedAtUtc": utc_now_iso(),
        "states": states_out,
    }
    write_validated_json(output_dir / "places" / "tr.json", payload, validate_places_payload)
    LOGGER.info("places/tr.json doğrulandı ve yazıldı (%d il).", len(states_out))
    return payload


def sync_year(
    client: DiyanetAwqatClient,
    output_dir: Path,
    year: int,
    *,
    city_filter: Optional[Sequence[int]] = None,
    include_eid: bool = True,
) -> None:
    places_path = output_dir / "places" / "tr.json"
    if not places_path.exists():
        raise FileNotFoundError(
            f"{places_path} bulunamadı. Önce --sync-places ile il/ilçe ağacını indirin."
        )
    places = json.loads(places_path.read_text(encoding="utf-8"))
    validate_places_payload(places)

    # 1. Religious days for the target year (if not already present)
    religious_path = output_dir / "religious_days" / f"{year}.json"
    if not religious_path.exists():
        raw_religious = client.get_religious_days_by_year(year)
        days_out = []
        for entry in raw_religious:
            r_date = normalize_iso_date(
                _pick_case_insensitive(entry, ("gregorianDate", "gregorianDateShort", "date"))
            )
            r_hijri = str(_pick_case_insensitive(entry, ("hijriDate", "hijriDateLong", "hijriDateShort")) or "").strip()
            r_name = str(_pick_case_insensitive(entry, ("name", "title")) or "").strip()
            days_out.append(
                {
                    "date": r_date,
                    "hijriDate": r_hijri,
                    "name": r_name,
                    "category": classify_religious_day(r_name),
                }
            )
        days_out.sort(key=lambda x: x["date"])
        religious_payload = {
            "schemaVersion": 1,
            "source": "diyanet_awqat_salah",
            "year": year,
            "generatedAtUtc": utc_now_iso(),
            "days": days_out,
        }
        write_validated_json(religious_path, religious_payload, validate_religious_days_payload)
        LOGGER.info("religious_days/%d.json doğrulandı (%d kayıt).", year, len(days_out))

    # 2. Annual prayer times & optional Eid times per city
    filter_set = set(city_filter) if city_filter else None
    start_date = f"{year}-01-01"
    end_date = f"{year}-12-31"

    for state in places["states"]:
        state_name = state["name"]
        for city in state["cities"]:
            city_id = int(city["cityId"])
            if filter_set is not None and city_id not in filter_set:
                continue

            city_path = output_dir / "times" / str(year) / f"{city_id}.json"
            if not city_path.exists():
                raw_days = client.get_prayer_times_date_range(city_id, start_date, end_date)
                mapped_days = sorted((map_prayer_day(d) for d in raw_days), key=lambda d: d["date"])
                city_payload = {
                    "schemaVersion": 1,
                    "source": "diyanet_awqat_salah",
                    "cityId": city_id,
                    "cityName": city["name"],
                    "stateName": state_name,
                    "year": year,
                    "timezone": "Europe/Istanbul",
                    "generatedAtUtc": utc_now_iso(),
                    "sha256": compute_days_sha256(mapped_days),
                    "days": mapped_days,
                }
                write_validated_json(city_path, city_payload, validate_city_year_payload)
                LOGGER.info("times/%d/%d.json (%s/%s) doğrulandı.", year, city_id, state_name, city["name"])

            if include_eid:
                eid_path = output_dir / "eid" / str(year) / f"{city_id}.json"
                if not eid_path.exists():
                    raw_eid = client.get_eid_times(city_id)
                    ram_date = _pick_case_insensitive(raw_eid, ("eidAlFitrDate", "ramadanEidDate"))
                    ram_time = _pick_case_insensitive(raw_eid, ("eidAlFitrTime", "ramadanEidTime"))
                    sac_date = _pick_case_insensitive(raw_eid, ("eidAlAdhaDate", "sacrificeEidDate"))
                    sac_time = _pick_case_insensitive(raw_eid, ("eidAlAdhaTime", "sacrificeEidTime"))
                    eid_payload = {
                        "schemaVersion": 1,
                        "source": "diyanet_awqat_salah",
                        "cityId": city_id,
                        "year": year,
                        "generatedAtUtc": utc_now_iso(),
                        "ramadanEidDate": normalize_iso_date(ram_date) if ram_date else None,
                        "ramadanEidTime": normalize_hhmm(ram_time) if ram_time else None,
                        "sacrificeEidDate": normalize_iso_date(sac_date) if sac_date else None,
                        "sacrificeEidTime": normalize_hhmm(sac_time) if sac_time else None,
                    }
                    write_validated_json(eid_path, eid_payload, validate_eid_payload)

    rebuild_manifest(output_dir)


def rebuild_manifest(output_dir: Path) -> Dict[str, Any]:
    places_path = output_dir / "places" / "tr.json"
    places = json.loads(places_path.read_text(encoding="utf-8"))
    city_count = sum(len(s["cities"]) for s in places["states"])

    times_root = output_dir / "times"
    available_years = sorted(
        int(p.name) for p in times_root.iterdir() if p.is_dir() and p.name.isdigit() and any(p.glob("*.json"))
    ) if times_root.exists() else []

    religious_paths: Dict[str, str] = {}
    religious_root = output_dir / "religious_days"
    if religious_root.exists():
        for file_path in sorted(religious_root.glob("*.json")):
            if file_path.stem.isdigit():
                religious_paths[file_path.stem] = f"religious_days/{file_path.name}"

    now_year = datetime.now(timezone.utc).year
    next_year = now_year + 1
    if next_year in available_years:
        next_year_status = "ready"
    elif datetime.now(timezone.utc).month >= 11:
        next_year_status = "pending"
    else:
        next_year_status = "unavailable"

    manifest = {
        "schemaVersion": 1,
        "source": "diyanet_awqat_salah",
        "generatedAtUtc": utc_now_iso(),
        "availableYears": available_years,
        "placesPath": "places/tr.json",
        "placesSha256": compute_file_sha256(places_path),
        "religiousDaysPaths": religious_paths,
        "cityCount": city_count,
        "nextYearStatus": next_year_status,
    }
    write_validated_json(output_dir / "manifest.json", manifest, validate_manifest_payload)
    return manifest


def inspect_schema(client: DiyanetAwqatClient) -> None:
    """Safely inspect live field structure without printing tokens or values."""
    quota = client.get_my_quota()
    countries = client.get_countries()
    report = {
        "quotaSchema": summarize_schema(quota),
        "countriesItemSchema": summarize_schema(countries[:1]),
    }
    print(json.dumps(report, ensure_ascii=False, indent=2))


def build_arg_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="Namaz Vakti Diyanet statik JSON üretici ve doğrulayıcı")
    parser.add_argument("--output-dir", type=Path, default=Path("public"), help="Statik JSON çıktı dizini")
    parser.add_argument(
        "--ledger-path",
        type=Path,
        default=Path(".cache/quota_ledger.json"),
        help="Önce-yaz kota defteri dosya yolu (GitHub Pages'e yayınlanmaz)",
    )
    parser.add_argument("--max-requests", type=int, default=80, help="Bu çalıştırmadaki en yüksek istek sayısı")
    parser.add_argument("--inspect-schema", action="store_true", help="Canlı API yanıt alan şemasını denetle")
    parser.add_argument("--sync-places", action="store_true", help="Türkiye il/ilçe listesini indir")
    parser.add_argument("--sync-year", type=int, default=None, help="Belirtilen yılın vakitlerini indir")
    parser.add_argument("--city-ids", type=str, default=None, help="Virgülle ayrılmış cityId filtresi")
    parser.add_argument("--skip-eid", action="store_true", help="Bayram namazı sorgularını atla")
    parser.add_argument("--validate-dir", type=Path, default=None, help="Belirtilen dizini çevrimdışı doğrula")
    return parser


def main(argv: Optional[Sequence[str]] = None) -> int:
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s: %(message)s")
    args = build_arg_parser().parse_args(argv)

    if args.validate_dir is not None:
        summary = validate_output_directory(args.validate_dir)
        LOGGER.info(
            "Doğrulama başarılı: %d dosya (%d şehir-yıl, %d bayram, %d dinî gün).",
            summary.checked_files,
            summary.city_year_files,
            summary.eid_files,
            summary.religious_day_files,
        )
        return 0

    if not (args.inspect_schema or args.sync_places or args.sync_year is not None):
        LOGGER.error("En az bir işlem seçin: --inspect-schema, --sync-places, --sync-year veya --validate-dir")
        return 2

    username = os.environ.get("DIYANET_USERNAME", "").strip()
    password = os.environ.get("DIYANET_PASSWORD", "").strip()
    if not username or not password:
        LOGGER.error("DIYANET_USERNAME ve DIYANET_PASSWORD ortam değişkenleri tanımlanmalıdır.")
        return 2

    ledger = QuotaLedger(args.ledger_path, max_requests_this_run=args.max_requests)
    client = DiyanetAwqatClient(username, password, ledger, logger=LOGGER)

    try:
        if args.inspect_schema:
            inspect_schema(client)
        if args.sync_places:
            sync_places(client, args.output_dir)
        if args.sync_year is not None:
            city_filter = (
                [int(x.strip()) for x in args.city_ids.split(",") if x.strip()]
                if args.city_ids
                else None
            )
            sync_year(
                client,
                args.output_dir,
                args.sync_year,
                city_filter=city_filter,
                include_eid=not args.skip_eid,
            )
    except QuotaExceededError as exc:
        LOGGER.warning("Kota koruması devreye girdi: %s", exc)
        return 0

    return 0


if __name__ == "__main__":
    sys.exit(main())
