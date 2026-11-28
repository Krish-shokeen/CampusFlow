import os
from dataclasses import dataclass
from pathlib import Path


@dataclass(frozen=True)
class Settings:
    app_title: str = "K. R. Mangalam University Mock ERP API"
    app_version: str = "1.0.0"
    university_id: str = "krm001"
    university_name: str = "K. R. MANGALAM UNIVERSITY"
    institution_code: str = "KRM001"
    source_system: str = "KRMU_MOCK_ERP"
    # Development-only bearer token (never treat as production authentication)
    bearer_token: str = os.getenv("MOCK_ERP_TOKEN", "nsu-dev-erp-token-2026")
    db_path: str = os.getenv(
        "MOCK_ERP_DB_PATH",
        str(Path(__file__).resolve().parent.parent / "krmu_mock_erp.db"),
    )


settings = Settings()
