from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field
from urllib.parse import urlsplit
import ipaddress

from urlhaus_service import check_url

app = FastAPI(
    title="ScamShield Threat Intelligence API",
    description="Backend API for ScamShield URL threat detection.",
    version="1.0.0"
)


class URLRequest(BaseModel):
    url: str = Field(min_length=1, max_length=2048)


def validate_url(url: str) -> str:
    url = url.strip()

    try:
        parsed = urlsplit(url)

        if parsed.scheme.lower() not in ("http", "https"):
            raise ValueError()

        if not parsed.hostname:
            raise ValueError()

        if parsed.username or parsed.password:
            raise ValueError()

        if any(char.isspace() for char in url):
            raise ValueError()

        try:
            ipaddress.ip_address(parsed.hostname)
        except ValueError:
            if "." not in parsed.hostname:
                raise ValueError()

        return url

    except ValueError:
        raise HTTPException(
            status_code=400,
            detail="Please provide a valid HTTP or HTTPS URL."
        )


@app.get("/")
def home():
    return {
        "application": "ScamShield Backend",
        "status": "running",
        "version": "1.0.0"
    }


@app.get("/health")
def health():
    return {
        "status": "healthy"
    }


@app.post("/api/v1/url-check")
def url_check(request: URLRequest):
    url = validate_url(request.url)

    try:
        result = check_url(url)

        return {
            "success": True,
            "checked_url": url,
            "source": "URLhaus",
            "threat_intelligence": result
        }

    except RuntimeError as exc:
        raise HTTPException(
            status_code=502,
            detail=str(exc)
        )
