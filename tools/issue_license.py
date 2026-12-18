#!/usr/bin/env python3
"""Offline FIELDIX license issuer. Keep the private signing key offline and secret."""
import argparse
import base64
import json
import uuid
import getpass
from datetime import datetime, timedelta, timezone
from pathlib import Path

from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding


PLAN_DAYS = {"monthly": 30, "quarterly": 90, "semiannual": 180, "yearly": 365}
PLAN_LABELS = {"monthly": "Monthly", "quarterly": "Quarterly", "semiannual": "Semiannual", "yearly": "Yearly"}


def b64url(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).decode("ascii").rstrip("=")


def main():
    parser = argparse.ArgumentParser(description="Issue an offline FIELDIX activation code")
    parser.add_argument("--private-key", required=True, help="Path to FIELDIX_PRIVATE_SIGNING_KEY.pem")
    parser.add_argument(
        "--device-id",
        action="append",
        required=True,
        help="Authorized device ID; repeat this option for each device in a multi-device license",
    )
    parser.add_argument("--edition", default="Standard", help="License edition label")
    parser.add_argument("--license-id", default=None, help="Optional license ID")
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--plan", choices=sorted(PLAN_DAYS), help="Preset plan: monthly (30 days), quarterly (90 days), semiannual (180 days), yearly (365 days)")
    group.add_argument("--expires-days", type=int, help="Validity duration in days")
    group.add_argument("--perpetual", action="store_true", help="Issue a perpetual license")
    args = parser.parse_args()

    if args.plan:
        args.expires_days = PLAN_DAYS[args.plan]
        if args.edition == "Standard":
            args.edition = PLAN_LABELS[args.plan]
    if args.expires_days is not None and args.expires_days < 1:
        parser.error("--expires-days must be at least 1")

    device_ids = list(dict.fromkeys(value.strip() for value in args.device_id if value.strip()))
    if not device_ids:
        parser.error("Provide at least one non-empty --device-id")
    if len(device_ids) != len(args.device_id):
        parser.error("Device IDs must not be empty")

    now = datetime.now(timezone.utc)
    expires_at = 0 if args.perpetual else int((now + timedelta(days=args.expires_days)).timestamp() * 1000)
    payload = {
        "product": "FIELDIX",
        "licenseId": args.license_id or f"FX-{uuid.uuid4().hex[:12].upper()}",
        "edition": args.edition,
        "deviceIds": device_ids,
        "issuedAt": int(now.timestamp() * 1000),
        "expiresAt": expires_at,
    }
    # Keep the legacy field for one-device licenses so older app builds can still read them.
    if len(device_ids) == 1:
        payload["deviceId"] = device_ids[0]

    payload_segment = b64url(json.dumps(payload, separators=(",", ":"), ensure_ascii=False).encode("utf-8"))
    key_data = Path(args.private_key).read_bytes()
    key_password = getpass.getpass("Private key passphrase: ").encode("utf-8")
    private_key = serialization.load_pem_private_key(key_data, password=key_password)
    signature = private_key.sign(
        payload_segment.encode("ascii"),
        padding.PKCS1v15(),
        hashes.SHA256(),
    )
    print(payload_segment + "." + b64url(signature))


if __name__ == "__main__":
    main()
