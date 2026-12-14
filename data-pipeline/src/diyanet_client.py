"""Diyanet Awqat Salah REST API client with strict secret redaction and quota enforcement.

Important security & architecture guarantees:
- Credentials are read ONLY from environment variables (GitHub Actions Secrets).
- Access & refresh tokens live strictly in memory; never written to disk or logs.
- Every network request passes through QuotaLedger.reserve_request() BEFORE I/O.
- Zero third-party dependencies (standard library urllib + ssl + json).
"""

from __future__ import annotations

import json
import logging
import re
import time
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass
from typing import Any, Dict, List, Optional, Sequence, Tuple

from quota_ledger import QuotaLedger

BASE_URL = "https://awqatsalah.diyanet.gov.tr"
TOKEN_REFRESH_MARGIN_SECONDS = 38 * 60  # Refresh in-memory before 45-min TTL expires


class SecretRedactingFilter(logging.Filter):
    """Scrubs Bearer tokens, JWTs, and known secrets from every log record."""

    JWT_RE = re.compile(r"eyJ[A-Za-z0-9_\-]+\.[A-Za-z0-9_\-]+\.[A-Za-z0-9_\-]+")
    BEARER_RE = re.compile(r"(Bearer\s+)[A-Za-z0-9._\-]+", re.IGNORECASE)
    REFRESH_PATH_RE = re.compile(r"(/Auth/RefreshToken/)[^\s/?#]+", re.IGNORECASE)

    def __init__(self, secrets: Sequence[str] = ()) -> None:
        super().__init__()
        self._secrets: List[str] = [s for s in secrets if s]

    def add_secret(self, secret: Optional[str]) -> None:
        if secret and secret not in self._secrets:
            self._secrets.append(secret)

    def redact(self, text: str) -> str:
        sanitized = self.JWT_RE.sub("[REDACTED_JWT]", text)
        sanitized = self.BEARER_RE.sub(r"\1[REDACTED_TOKEN]", sanitized)
        sanitized = self.REFRESH_PATH_RE.sub(r"\1[REDACTED_REFRESH]", sanitized)
        for secret in self._secrets:
            sanitized = sanitized.replace(secret, "[REDACTED_SECRET]")
        return sanitized

    def filter(self, record: logging.LogRecord) -> bool:
        if isinstance(record.msg, str):
            record.msg = self.redact(record.msg)
        if record.args:
            if isinstance(record.args, tuple):
                record.args = tuple(
                    self.redact(arg) if isinstance(arg, str) else arg for arg in record.args
                )
            elif isinstance(record.args, dict):
                record.args = {
                    k: (self.redact(v) if isinstance(v, str) else v)
                    for k, v in record.args.items()
                }
        return True


class DiyanetApiError(RuntimeError):
    """Sanitized API error that never embeds tokens or passwords."""


@dataclass
class AuthSession:
    access_token: str
    refresh_token: Optional[str]
    acquired_monotonic: float


def _pick_case_insensitive(mapping: Dict[str, Any], candidates: Sequence[str]) -> Any:
    lowered = {k.lower(): v for k, v in mapping.items()}
    for name in candidates:
        if name.lower() in lowered and lowered[name.lower()] is not None:
            return lowered[name.lower()]
    return None


def _unwrap_envelope(payload: Any) -> Any:
    """Unwrap Awqat Salah Result<T> envelope ({success, message, data}) if present."""
    if isinstance(payload, dict):
        success_val = _pick_case_insensitive(payload, ("success", "isSuccess"))
        if success_val is False:
            msg = _pick_case_insensitive(payload, ("message", "error", "title")) or "API başarısız yanıt döndü"
            raise DiyanetApiError(f"Awqat Salah hata yanıtı: {msg}")
        if "data" in payload:
            return payload["data"]
        if "Data" in payload:
            return payload["Data"]
    return payload


def summarize_schema(obj: Any, *, depth: int = 0) -> Any:
    """Return only key names and Python types for --inspect-schema (no values)."""
    if depth > 3:
        return type(obj).__name__
    if isinstance(obj, dict):
        return {k: summarize_schema(v, depth=depth + 1) for k, v in obj.items()}
    if isinstance(obj, list):
        if not obj:
            return ["<empty>"]
        return [summarize_schema(obj[0], depth=depth + 1)]
    return type(obj).__name__


class DiyanetAwqatClient:
    """Quota-guarded client for https://awqatsalah.diyanet.gov.tr."""

    def __init__(
        self,
        username: str,
        password: str,
        ledger: QuotaLedger,
        *,
        base_url: str = BASE_URL,
        timeout_seconds: int = 30,
        logger: Optional[logging.Logger] = None,
        transport=None,
    ) -> None:
        if not username or not password:
            raise ValueError("DIYANET_USERNAME ve DIYANET_PASSWORD ortam değişkenleri gereklidir.")
        self._username = username
        self._password = password
        self._ledger = ledger
        self._base_url = base_url.rstrip("/")
        self._timeout = timeout_seconds
        self._session: Optional[AuthSession] = None
        self._transport = transport or urllib.request.urlopen

        self._logger = logger or logging.getLogger("namaz_vakti.diyanet")
        self._redactor = SecretRedactingFilter([username, password])
        self._logger.addFilter(self._redactor)

    def _raw_http_json(
        self,
        method: str,
        path: str,
        *,
        endpoint_group: str,
        param_key: str,
        body: Optional[Dict[str, Any]] = None,
        require_auth: bool = True,
    ) -> Any:
        headers = {
            "Accept": "application/json",
            "User-Agent": "NamazVakti-StaticSync/1.0 (+https://github.com)",
        }
        if require_auth:
            self._ensure_authenticated()
            assert self._session is not None
            headers["Authorization"] = f"Bearer {self._session.access_token}"

        encoded_body: Optional[bytes] = None
        if body is not None:
            encoded_body = json.dumps(body, ensure_ascii=False).encode("utf-8")
            headers["Content-Type"] = "application/json"

        # CRITICAL: Reserve quota BEFORE performing any network call.
        decision = self._ledger.reserve_request(endpoint_group, param_key)
        self._logger.info(
            "İstek rezerve edildi: %s [%d/%d aylık, çalıştırma #%d]",
            decision.bucket_key,
            decision.used_after,
            decision.limit,
            decision.run_used_after,
        )

        url = f"{self._base_url}{path}"
        request = urllib.request.Request(url=url, data=encoded_body, headers=headers, method=method)

        try:
            with self._transport(request, timeout=self._timeout) as response:
                status = getattr(response, "status", 200)
                raw_bytes = response.read()
                if not (200 <= status < 300):
                    self._ledger.record_outcome(endpoint_group, param_key, succeeded=False)
                    raise DiyanetApiError(f"HTTP {status} yanıtı alındı ({endpoint_group})")
                decoded = json.loads(raw_bytes.decode("utf-8"))
                self._ledger.record_outcome(endpoint_group, param_key, succeeded=True)
                return decoded
        except urllib.error.HTTPError as exc:
            self._ledger.record_outcome(endpoint_group, param_key, succeeded=False)
            safe_reason = self._redactor.redact(f"HTTP {exc.code} ({endpoint_group})")
            raise DiyanetApiError(safe_reason) from None
        except urllib.error.URLError as exc:
            self._ledger.record_outcome(endpoint_group, param_key, succeeded=False)
            safe_reason = self._redactor.redact(f"Ağ hatası ({endpoint_group}): {exc.reason}")
            raise DiyanetApiError(safe_reason) from None
        except json.JSONDecodeError:
            self._ledger.record_outcome(endpoint_group, param_key, succeeded=False)
            raise DiyanetApiError(f"Geçersiz JSON yanıtı ({endpoint_group})") from None

    def login(self) -> None:
        payload = self._raw_http_json(
            "POST",
            "/Auth/Login",
            endpoint_group="auth_login",
            param_key="session",
            body={"email": self._username, "userName": self._username, "password": self._password},
            require_auth=False,
        )
        data = _unwrap_envelope(payload)
        if not isinstance(data, dict):
            raise DiyanetApiError("Auth/Login yanıtında token nesnesi bulunamadı.")

        access = _pick_case_insensitive(data, ("accessToken", "token"))
        refresh = _pick_case_insensitive(data, ("refreshToken",))
        if not isinstance(access, str) or not access:
            raise DiyanetApiError("Auth/Login accessToken dönmedi.")

        self._redactor.add_secret(access)
        self._redactor.add_secret(refresh)
        self._session = AuthSession(
            access_token=access,
            refresh_token=refresh if isinstance(refresh, str) and refresh else None,
            acquired_monotonic=time.monotonic(),
        )
        self._logger.info("Awqat Salah oturumu açıldı (token bellekte tutuluyor).")

    def refresh_session(self) -> None:
        if self._session is None or not self._session.refresh_token:
            self.login()
            return
        encoded_token = urllib.parse.quote(self._session.refresh_token, safe="")
        payload = self._raw_http_json(
            "GET",
            f"/Auth/RefreshToken/{encoded_token}",
            endpoint_group="auth_refresh",
            param_key="session",
            require_auth=False,
        )
        data = _unwrap_envelope(payload)
        if not isinstance(data, dict):
            raise DiyanetApiError("RefreshToken yanıtında token nesnesi bulunamadı.")
        access = _pick_case_insensitive(data, ("accessToken", "token"))
        refresh = _pick_case_insensitive(data, ("refreshToken",))
        if not isinstance(access, str) or not access:
            raise DiyanetApiError("RefreshToken yeni accessToken dönmedi.")
        self._redactor.add_secret(access)
        self._redactor.add_secret(refresh)
        self._session = AuthSession(
            access_token=access,
            refresh_token=refresh if isinstance(refresh, str) and refresh else None,
            acquired_monotonic=time.monotonic(),
        )
        self._logger.info("Awqat Salah erişim token'ı yenilendi.")

    def _ensure_authenticated(self) -> None:
        if self._session is None:
            self.login()
            return
        elapsed = time.monotonic() - self._session.acquired_monotonic
        if elapsed >= TOKEN_REFRESH_MARGIN_SECONDS:
            self.refresh_session()

    def get_my_quota(self) -> Any:
        return _unwrap_envelope(
            self._raw_http_json(
                "GET",
                "/api/Quota/My",
                endpoint_group="quota_my",
                param_key="self",
            )
        )

    def get_countries(self) -> List[Dict[str, Any]]:
        data = _unwrap_envelope(
            self._raw_http_json(
                "GET",
                "/api/v2/Place/Countries",
                endpoint_group="place_countries",
                param_key="all",
            )
        )
        if not isinstance(data, list):
            raise DiyanetApiError("Place/Countries yanıtı liste değil.")
        return data

    def get_states(self, country_id: int) -> List[Dict[str, Any]]:
        data = _unwrap_envelope(
            self._raw_http_json(
                "GET",
                f"/api/v2/Place/States/{country_id}",
                endpoint_group="place_states",
                param_key=str(country_id),
            )
        )
        if not isinstance(data, list):
            raise DiyanetApiError(f"Place/States/{country_id} yanıtı liste değil.")
        return data

    def get_cities(self, state_id: int) -> List[Dict[str, Any]]:
        data = _unwrap_envelope(
            self._raw_http_json(
                "GET",
                f"/api/v2/Place/Cities/{state_id}",
                endpoint_group="place_cities",
                param_key=str(state_id),
            )
        )
        if not isinstance(data, list):
            raise DiyanetApiError(f"Place/Cities/{state_id} yanıtı liste değil.")
        return data

    def get_prayer_times_date_range(
        self, city_id: int, start_date: str, end_date: str
    ) -> List[Dict[str, Any]]:
        data = _unwrap_envelope(
            self._raw_http_json(
                "POST",
                "/api/PrayerTime/DateRange",
                endpoint_group="prayer_time_date_range",
                param_key=f"{city_id}:{start_date}:{end_date}",
                body={"cityId": city_id, "startDate": start_date, "endDate": end_date},
            )
        )
        if not isinstance(data, list):
            raise DiyanetApiError(f"DateRange({city_id}) yanıtı liste değil.")
        return data

    def get_eid_times(self, city_id: int) -> Dict[str, Any]:
        data = _unwrap_envelope(
            self._raw_http_json(
                "GET",
                f"/api/PrayerTime/Eid/{city_id}",
                endpoint_group="prayer_time_eid",
                param_key=str(city_id),
            )
        )
        if not isinstance(data, dict):
            raise DiyanetApiError(f"Eid({city_id}) yanıtı nesne değil.")
        return data

    def get_religious_days_by_year(self, year: int) -> List[Dict[str, Any]]:
        data = _unwrap_envelope(
            self._raw_http_json(
                "GET",
                f"/api/IslamicReligiousDay/ByYear?year={year}",
                endpoint_group="religious_days",
                param_key=str(year),
            )
        )
        if not isinstance(data, list):
            raise DiyanetApiError(f"IslamicReligiousDay/ByYear({year}) yanıtı liste değil.")
        return data
