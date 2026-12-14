"""Mathematical and structural validator for Namaz Vakti static JSON files.

Validation rules:
- Exact full-year day coverage: 365 days (366 on leap years), sorted YYYY-01-01 .. YYYY-12-31.
- No missing or duplicate dates.
- Strict HH:MM format (00:00 .. 23:59) for all six daily prayer times.
- Strict chronological order every day:
    imsak < gunes < ogle < ikindi < aksam < yatsi
- Non-empty Hijri date string on every day.
- Atomic file writer that validates BEFORE replacing any existing file.
"""

from __future__ import annotations

import calendar
import hashlib
import json
import os
import re
import tempfile
from dataclasses import dataclass
from datetime import date, timedelta
from pathlib import Path
from typing import Any, Dict, Iterable, List, Sequence, Tuple

TIME_RE = re.compile(r"^([01][0-9]|2[0-3]):([0-5][0-9])$")
DATE_RE = re.compile(r"^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
SHA256_RE = re.compile(r"^[a-f0-9]{64}$")

PRAYER_ORDER: Tuple[str, ...] = ("imsak", "gunes", "ogle", "ikindi", "aksam", "yatsi")
ALLOWED_RELIGIOUS_CATEGORIES = frozenset({"kandil", "bayram", "ramazan", "diger"})


class ValidationError(ValueError):
    """Raised when a static dataset fails schema or chronological validation."""

    def __init__(self, errors: Sequence[str]) -> None:
        self.errors = list(errors)
        super().__init__("; ".join(self.errors))


@dataclass(frozen=True)
class ValidationSummary:
    checked_files: int
    city_year_files: int
    eid_files: int
    religious_day_files: int


def parse_hhmm_to_minutes(value: Any) -> int:
    if not isinstance(value, str):
        raise ValueError(f"Saat metin değil: {value!r}")
    match = TIME_RE.match(value.strip())
    if not match:
        raise ValueError(f"Geçersiz HH:MM saat biçimi: {value!r}")
    return int(match.group(1)) * 60 + int(match.group(2))


def compute_days_sha256(days: Sequence[Dict[str, Any]]) -> str:
    canonical = json.dumps(days, ensure_ascii=False, sort_keys=True, separators=(",", ":"))
    return hashlib.sha256(canonical.encode("utf-8")).hexdigest()


def compute_file_sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(65536), b""):
            digest.update(chunk)
    return digest.hexdigest()


def expected_dates_for_year(year: int) -> List[str]:
    total_days = 366 if calendar.isleap(year) else 365
    start = date(year, 1, 1)
    return [(start + timedelta(days=offset)).isoformat() for offset in range(total_days)]


def validate_places_payload(payload: Dict[str, Any]) -> None:
    errors: List[str] = []
    if payload.get("schemaVersion") != 1:
        errors.append("places.schemaVersion 1 olmalıdır")
    if payload.get("source") != "diyanet_awqat_salah":
        errors.append("places.source 'diyanet_awqat_salah' olmalıdır")
    states = payload.get("states")
    if not isinstance(states, list) or not states:
        errors.append("places.states boş olamaz")
    else:
        seen_states = set()
        seen_cities = set()
        for st in states:
            sid = st.get("stateId")
            sname = st.get("name")
            if not isinstance(sid, int) or sid < 1:
                errors.append(f"Geçersiz stateId: {sid!r}")
            elif sid in seen_states:
                errors.append(f"Yinelenen stateId: {sid}")
            else:
                seen_states.add(sid)
            if not isinstance(sname, str) or not sname.strip():
                errors.append(f"Boş il adı (stateId={sid})")
            cities = st.get("cities")
            if not isinstance(cities, list) or not cities:
                errors.append(f"İlçeler boş olamaz (stateId={sid})")
                continue
            for city in cities:
                cid = city.get("cityId")
                cname = city.get("name")
                if not isinstance(cid, int) or cid < 1:
                    errors.append(f"Geçersiz cityId: {cid!r}")
                elif cid in seen_cities:
                    errors.append(f"Yinelenen cityId: {cid}")
                else:
                    seen_cities.add(cid)
                if city.get("stateId") != sid:
                    errors.append(f"city.stateId uyuşmuyor (cityId={cid})")
                if not isinstance(cname, str) or not cname.strip():
                    errors.append(f"Boş ilçe adı (cityId={cid})")
    if errors:
        raise ValidationError(errors)


def validate_city_year_payload(payload: Dict[str, Any]) -> None:
    errors: List[str] = []

    if payload.get("schemaVersion") != 1:
        errors.append("schemaVersion 1 olmalıdır")
    if payload.get("source") != "diyanet_awqat_salah":
        errors.append("source 'diyanet_awqat_salah' olmalıdır")

    year = payload.get("year")
    if not isinstance(year, int) or not (2024 <= year <= 2100):
        errors.append(f"Geçersiz yıl: {year!r}")
        raise ValidationError(errors)

    city_id = payload.get("cityId")
    if not isinstance(city_id, int) or city_id < 1:
        errors.append(f"Geçersiz cityId: {city_id!r}")
    for text_field in ("cityName", "stateName", "timezone", "generatedAtUtc"):
        val = payload.get(text_field)
        if not isinstance(val, str) or not val.strip():
            errors.append(f"Eksik veya boş alan: {text_field}")

    days = payload.get("days")
    if not isinstance(days, list):
        errors.append("days dizisi eksik")
        raise ValidationError(errors)

    expected = expected_dates_for_year(year)
    if len(days) != len(expected):
        errors.append(
            f"{year} yılı için {len(expected)} gün bekleniyor, {len(days)} gün bulundu (cityId={city_id})"
        )

    actual_dates: List[str] = []
    for index, entry in enumerate(days):
        if not isinstance(entry, dict):
            errors.append(f"days[{index}] nesne değil")
            continue
        day_date = entry.get("date")
        if not isinstance(day_date, str) or not DATE_RE.match(day_date):
            errors.append(f"days[{index}].date geçersiz: {day_date!r}")
        else:
            actual_dates.append(day_date)

        hijri = entry.get("hijriDate")
        if not isinstance(hijri, str) or not hijri.strip():
            errors.append(f"{day_date}: hijriDate boş olamaz")

        minutes: List[int] = []
        time_ok = True
        for key in PRAYER_ORDER:
            try:
                minutes.append(parse_hhmm_to_minutes(entry.get(key)))
            except ValueError as exc:
                errors.append(f"{day_date}.{key}: {exc}")
                time_ok = False

        if time_ok:
            for pos in range(len(PRAYER_ORDER) - 1):
                if not (minutes[pos] < minutes[pos + 1]):
                    errors.append(
                        f"{day_date}: vakit sırası hatalı "
                        f"({PRAYER_ORDER[pos]}={entry[PRAYER_ORDER[pos]]} >= "
                        f"{PRAYER_ORDER[pos + 1]}={entry[PRAYER_ORDER[pos + 1]]})"
                    )

    if len(actual_dates) == len(expected) and actual_dates != expected:
        missing = sorted(set(expected) - set(actual_dates))
        extras = sorted(set(actual_dates) - set(expected))
        if missing:
            errors.append(f"Eksik günler (ilk 5): {missing[:5]}")
        if extras:
            errors.append(f"Fazla/yıl dışı günler (ilk 5): {extras[:5]}")
        if not missing and not extras:
            errors.append("days dizisi tarihe göre artan sırada değil veya yinelenen tarih var")

    declared_sha = payload.get("sha256")
    computed_sha = compute_days_sha256(days)
    if not isinstance(declared_sha, str) or not SHA256_RE.match(declared_sha):
        errors.append("sha256 geçerli 64 karakter hex değil")
    elif declared_sha != computed_sha:
        errors.append(f"sha256 uyuşmuyor (beklenen={computed_sha}, dosyada={declared_sha})")

    if errors:
        raise ValidationError(errors)


def validate_eid_payload(payload: Dict[str, Any]) -> None:
    errors: List[str] = []
    if payload.get("schemaVersion") != 1:
        errors.append("eid.schemaVersion 1 olmalıdır")
    if payload.get("source") != "diyanet_awqat_salah":
        errors.append("eid.source 'diyanet_awqat_salah' olmalıdır")
    if not isinstance(payload.get("cityId"), int) or payload["cityId"] < 1:
        errors.append("eid.cityId geçersiz")
    if not isinstance(payload.get("year"), int) or not (2024 <= payload["year"] <= 2100):
        errors.append("eid.year geçersiz")

    for date_key in ("ramadanEidDate", "sacrificeEidDate"):
        val = payload.get(date_key)
        if val is not None and (not isinstance(val, str) or not DATE_RE.match(val)):
            errors.append(f"eid.{date_key} geçersiz tarih: {val!r}")
    for time_key in ("ramadanEidTime", "sacrificeEidTime"):
        val = payload.get(time_key)
        if val is not None:
            try:
                parse_hhmm_to_minutes(val)
            except ValueError as exc:
                errors.append(f"eid.{time_key}: {exc}")

    if errors:
        raise ValidationError(errors)


def validate_religious_days_payload(payload: Dict[str, Any]) -> None:
    errors: List[str] = []
    if payload.get("schemaVersion") != 1:
        errors.append("religious_days.schemaVersion 1 olmalıdır")
    if payload.get("source") != "diyanet_awqat_salah":
        errors.append("religious_days.source 'diyanet_awqat_salah' olmalıdır")
    year = payload.get("year")
    if not isinstance(year, int) or not (2024 <= year <= 2100):
        errors.append("religious_days.year geçersiz")
    days = payload.get("days")
    if not isinstance(days, list):
        errors.append("religious_days.days liste olmalıdır")
    else:
        for idx, item in enumerate(days):
            d = item.get("date")
            if not isinstance(d, str) or not DATE_RE.match(d):
                errors.append(f"religious_days.days[{idx}].date geçersiz: {d!r}")
            if not isinstance(item.get("hijriDate"), str) or not item["hijriDate"].strip():
                errors.append(f"religious_days.days[{idx}].hijriDate boş")
            if not isinstance(item.get("name"), str) or not item["name"].strip():
                errors.append(f"religious_days.days[{idx}].name boş")
            if item.get("category") not in ALLOWED_RELIGIOUS_CATEGORIES:
                errors.append(f"religious_days.days[{idx}].category geçersiz")
    if errors:
        raise ValidationError(errors)


def validate_manifest_payload(payload: Dict[str, Any]) -> None:
    errors: List[str] = []
    if payload.get("schemaVersion") != 1:
        errors.append("manifest.schemaVersion 1 olmalıdır")
    if payload.get("source") != "diyanet_awqat_salah":
        errors.append("manifest.source 'diyanet_awqat_salah' olmalıdır")
    years = payload.get("availableYears")
    if not isinstance(years, list) or not years or not all(isinstance(y, int) for y in years):
        errors.append("manifest.availableYears en az bir yıl içermelidir")
    sha = payload.get("placesSha256")
    if not isinstance(sha, str) or not SHA256_RE.match(sha):
        errors.append("manifest.placesSha256 geçersiz")
    if payload.get("nextYearStatus") not in {"ready", "pending", "unavailable"}:
        errors.append("manifest.nextYearStatus geçersiz")
    if not isinstance(payload.get("cityCount"), int) or payload["cityCount"] < 1:
        errors.append("manifest.cityCount >= 1 olmalıdır")
    if errors:
        raise ValidationError(errors)


def write_validated_json(target_path: Path, payload: Dict[str, Any], validator_fn) -> None:
    """Validate payload FIRST, then atomically replace target_path."""
    validator_fn(payload)
    target_path.parent.mkdir(parents=True, exist_ok=True)
    fd, tmp_name = tempfile.mkstemp(
        dir=str(target_path.parent),
        prefix=f".{target_path.name}_",
        suffix=".tmp",
    )
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as handle:
            json.dump(payload, handle, ensure_ascii=False, indent=2)
            handle.write("\n")
            handle.flush()
            os.fsync(handle.fileno())
        os.replace(tmp_name, target_path)
    except Exception:
        if os.path.exists(tmp_name):
            os.unlink(tmp_name)
        raise


def validate_output_directory(output_dir: Path) -> ValidationSummary:
    """Validate an entire GitHub Pages output directory offline."""
    output_dir = Path(output_dir)
    if not output_dir.exists():
        raise ValidationError([f"Çıktı dizini bulunamadı: {output_dir}"])

    checked = 0
    city_year_count = 0
    eid_count = 0
    religious_count = 0

    manifest_path = output_dir / "manifest.json"
    if manifest_path.exists():
        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
        validate_manifest_payload(manifest)
        checked += 1
        places_path = output_dir / manifest["placesPath"]
        if not places_path.exists():
            raise ValidationError([f"manifest.placesPath bulunamadı: {places_path}"])
        actual_places_sha = compute_file_sha256(places_path)
        if actual_places_sha != manifest["placesSha256"]:
            raise ValidationError(["places.json SHA-256 özeti manifest ile uyuşmuyor"])

    places_file = output_dir / "places" / "tr.json"
    if places_file.exists():
        validate_places_payload(json.loads(places_file.read_text(encoding="utf-8")))
        checked += 1

    times_root = output_dir / "times"
    if times_root.exists():
        for file_path in sorted(times_root.glob("*/*.json")):
            validate_city_year_payload(json.loads(file_path.read_text(encoding="utf-8")))
            checked += 1
            city_year_count += 1

    eid_root = output_dir / "eid"
    if eid_root.exists():
        for file_path in sorted(eid_root.glob("*/*.json")):
            validate_eid_payload(json.loads(file_path.read_text(encoding="utf-8")))
            checked += 1
            eid_count += 1

    religious_root = output_dir / "religious_days"
    if religious_root.exists():
        for file_path in sorted(religious_root.glob("*.json")):
            validate_religious_days_payload(json.loads(file_path.read_text(encoding="utf-8")))
            checked += 1
            religious_count += 1

    if checked == 0:
        raise ValidationError([f"Doğrulanacak JSON dosyası bulunamadı: {output_dir}"])

    return ValidationSummary(
        checked_files=checked,
        city_year_files=city_year_count,
        eid_files=eid_count,
        religious_day_files=religious_count,
    )
