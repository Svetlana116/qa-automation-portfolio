"""Fail closed on missing, corrupt or structurally unrelated pricing-service artifacts."""
import hashlib
from pathlib import Path
import sys
from zipfile import BadZipFile, ZipFile


def validate(jar_path: Path) -> None:
    if not jar_path.is_file() or not jar_path.stat().st_size:
        raise ValueError(f"Missing or empty pricing-service bootJar: {jar_path}")
    launch = "org.springframework.boot.loader.launch.JarLauncher"
    start = "dev.qaportfolio.pricing.PricingApplicationKt"
    classes = (
        launch.replace(".", "/") + ".class",
        "BOOT-INF/classes/" + start.replace(".", "/") + ".class",
        "BOOT-INF/classes/dev/qaportfolio/pricing/PricingApplication.class",
        "BOOT-INF/classes/dev/qaportfolio/pricing/api/QuoteController.class",
    )
    try:
        with ZipFile(jar_path) as jar:
            manifest = jar.read("META-INF/MANIFEST.MF").decode("utf-8")
            # Manifest continuation lines begin with a space; inspect only the main section.
            manifest = manifest.replace("\r\n", "\n").replace("\n ", "")
            fields = dict(line.split(": ", 1) for line in manifest.split("\n\n", 1)[0].splitlines())
            if fields.get("Main-Class") != launch or fields.get("Start-Class") != start:
                raise ValueError("Not an executable pricing-service Spring Boot archive")
            for name in classes:
                if not jar.read(name).startswith(b"\xca\xfe\xba\xbe"):
                    raise ValueError(f"Missing Java class signature: {name}")
            if not any(path.startswith("BOOT-INF/lib/spring-boot-") and path.endswith(".jar")
                       for path in jar.namelist()):
                raise ValueError("Spring Boot runtime dependencies are missing")
            damaged = jar.testzip()
            if damaged:
                raise ValueError(f"Corrupt JAR member: {damaged}")
    except (BadZipFile, KeyError, UnicodeError) as error:
        raise ValueError(f"Invalid pricing-service bootJar: {error}") from error


if __name__ == "__main__":
    path = Path(sys.argv[1])
    try:
        validate(path)
        with path.open("rb") as artifact:
            digest = hashlib.file_digest(artifact, "sha256").hexdigest()
    except (OSError, ValueError) as error:
        sys.exit(str(error))
    print(f"Verified pricing-service bootJar: {path.name}, {path.stat().st_size} bytes, sha256={digest}")
