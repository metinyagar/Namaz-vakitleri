"""Write-ahead quota ledger for Diyanet Awqat Salah API.

Rules enforced:
- Every request MUST be recorded and flushed to disk BEFORE the HTTP call is sent.
- Failed requests (network error, HTTP 4xx/5xx, timeout) remain counted.
- Strict per-(endpoint, param_key) monthly limit (default 10; DateRange per-city monthly limit 10).
- Optional global per-run request ceiling (--max-requests) to allow safe batched execution.
- Never stores credentials or tokens.
"""

from __future__ import annotations

import json
import os
import tempfile
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path
from typing import Dict, Optional


class QuotaExceededError(RuntimeError):
    """Raised when a local or remote quota limit would be exceeded."""


@dataclass(frozen=True)
class QuotaDecision:
    month_key: str
    bucket_key: str
    used_after: int
    limit: int
    run_used_after: int
    run_limit: Optional[int]


class QuotaLedger:
    """Persistent write-ahead quota ledger backed by a local JSON file."""

    DEFAULT_ENDPOINT_LIMIT = 10
    DEFAULT_DATERANGE_LIMIT = 10

    def __init__(
        self,
        ledger_path: Path,
        *,
        default_limit: int = DEFAULT_ENDPOINT_LIMIT,
        daterange_limit: int = DEFAULT_DATERANGE_LIMIT,
        max_requests_this_run: Optional[int] = None,
        now_provider=None,
    ) -> None:
        if default_limit < 1 or daterange_limit < 1:
            raise ValueError("Quota limits must be >= 1")
        self.ledger_path = Path(ledger_path)
        self.default_limit = default_limit
        self.daterange_limit = daterange_limit
        self.max_requests_this_run = max_requests_this_run
        self._now_provider = now_provider or (lambda: datetime.now(timezone.utc))
        self._run_count = 0
        self._data: Dict[str, dict] = self._load()

    def _current_month_key(self) -> str:
        return self._now_provider().strftime("%Y-%m")

    def _now_iso(self) -> str:
        return self._now_provider().replace(microsecond=0).isoformat().replace("+00:00", "Z")

    def _load(self) -> Dict[str, dict]:
        if not self.ledger_path.exists():
            return {"version": 1, "months": {}}
        with self.ledger_path.open("r", encoding="utf-8") as handle:
            parsed = json.load(handle)
        if not isinstance(parsed, dict) or "months" not in parsed:
            raise ValueError(f"Invalid quota ledger format at {self.ledger_path}")
        return parsed

    def _atomic_save(self) -> None:
        self.ledger_path.parent.mkdir(parents=True, exist_ok=True)
        fd, tmp_name = tempfile.mkstemp(
            dir=str(self.ledger_path.parent),
            prefix=".quota_ledger_",
            suffix=".tmp",
        )
        try:
            with os.fdopen(fd, "w", encoding="utf-8") as handle:
                json.dump(self._data, handle, ensure_ascii=False, indent=2, sort_keys=True)
                handle.flush()
                os.fsync(handle.fileno())
            os.replace(tmp_name, self.ledger_path)
        except Exception:
            if os.path.exists(tmp_name):
                os.unlink(tmp_name)
            raise

    def limit_for(self, endpoint_group: str) -> int:
        if endpoint_group == "prayer_time_date_range":
            return self.daterange_limit
        return self.default_limit

    def get_usage(self, endpoint_group: str, param_key: str) -> int:
        month_key = self._current_month_key()
        bucket_key = f"{endpoint_group}:{param_key}"
        month_bucket = self._data.get("months", {}).get(month_key, {})
        entry = month_bucket.get(bucket_key, {})
        return int(entry.get("total", 0))

    @property
    def run_count(self) -> int:
        return self._run_count

    def reserve_request(self, endpoint_group: str, param_key: str) -> QuotaDecision:
        """Reserve and persist one request BEFORE executing network I/O."""
        if self.max_requests_this_run is not None and self._run_count >= self.max_requests_this_run:
            raise QuotaExceededError(
                f"Bu çalıştırma için üst sınır ({self.max_requests_this_run} istek) doldu; işlem durduruldu."
            )

        month_key = self._current_month_key()
        bucket_key = f"{endpoint_group}:{param_key}"
        limit = self.limit_for(endpoint_group)

        months = self._data.setdefault("months", {})
        month_bucket = months.setdefault(month_key, {})
        entry = month_bucket.setdefault(
            bucket_key,
            {"total": 0, "succeeded": 0, "failed": 0, "lastRequestUtc": None},
        )

        current_total = int(entry["total"])
        if current_total >= limit:
            raise QuotaExceededError(
                f"Kota sınırına ulaşıldı ({month_key} / {bucket_key}: {current_total}/{limit})."
            )

        # Write-ahead increment BEFORE the HTTP request runs so crashes/failures still count.
        entry["total"] = current_total + 1
        entry["lastRequestUtc"] = self._now_iso()
        self._run_count += 1
        self._atomic_save()

        return QuotaDecision(
            month_key=month_key,
            bucket_key=bucket_key,
            used_after=entry["total"],
            limit=limit,
            run_used_after=self._run_count,
            run_limit=self.max_requests_this_run,
        )

    def record_outcome(self, endpoint_group: str, param_key: str, *, succeeded: bool) -> None:
        """Record final HTTP outcome without ever decrementing the total count."""
        month_key = self._current_month_key()
        bucket_key = f"{endpoint_group}:{param_key}"
        entry = self._data.get("months", {}).get(month_key, {}).get(bucket_key)
        if entry is None:
            return
        if succeeded:
            entry["succeeded"] = int(entry.get("succeeded", 0)) + 1
        else:
            entry["failed"] = int(entry.get("failed", 0)) + 1
        self._atomic_save()
