import os
import requests
from dotenv import load_dotenv

load_dotenv()

URLHAUS_API = "https://urlhaus-api.abuse.ch/v1/url/"


def check_url(url: str) -> dict:
    api_key = os.getenv("URLHAUS_AUTH_KEY")

    if not api_key:
        raise RuntimeError("URLhaus API key is not configured.")

    headers = {
        "Auth-Key": api_key
    }

    try:
        response = requests.post(
            URLHAUS_API,
            headers=headers,
            data={"url": url},
            timeout=15
        )

        response.raise_for_status()
        result = response.json()

    except requests.RequestException as exc:
        raise RuntimeError(
            "Threat intelligence service is unavailable."
        ) from exc

    except ValueError as exc:
        raise RuntimeError(
            "Invalid response from URLhaus."
        ) from exc

    query_status = result.get("query_status")

    if query_status == "no_results":
        return {
            "listed": False,
            "status": "not_found",
            "message": "URL was not found in the URLhaus database."
        }

    if query_status == "ok":
        return {
            "listed": True,
            "status": "malicious",
            "urlhaus_id": result.get("id"),
            "url_status": result.get("url_status"),
            "threat": result.get("threat"),
            "tags": result.get("tags", []),
            "date_added": result.get("date_added"),
            "message": "URL is listed in the URLhaus malware database."
        }

    raise RuntimeError(
        f"Unexpected URLhaus response: {query_status}"
    )
