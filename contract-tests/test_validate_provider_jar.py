"""Offline controls for the prebuilt-artifact gate; fixtures are synthetic ZIP files."""
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from zipfile import ZipFile

from validate_provider_jar import validate

MANIFEST = (
    "Manifest-Version: 1.0\r\n"
    "Main-Class: org.springframework.boot.loader.launch.JarLauncher\r\n"
    "Start-Class: dev.qaportfolio.pricing.PricingApplicationKt\r\n\r\n"
)
CLASSES = (
    "org/springframework/boot/loader/launch/JarLauncher.class",
    "BOOT-INF/classes/dev/qaportfolio/pricing/PricingApplicationKt.class",
    "BOOT-INF/classes/dev/qaportfolio/pricing/PricingApplication.class",
    "BOOT-INF/classes/dev/qaportfolio/pricing/api/QuoteController.class",
)


class ProviderJarGateTest(unittest.TestCase):
    def setUp(self):
        self.directory = TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.jar = Path(self.directory.name) / "pricing-service.jar"

    def fixture(self, manifest=MANIFEST, classes=CLASSES):
        with ZipFile(self.jar, "w") as jar:
            jar.writestr("META-INF/MANIFEST.MF", manifest)
            for name in classes:
                jar.writestr(name, bytes.fromhex("CAFEBABE00000045"))
            jar.writestr("BOOT-INF/lib/spring-boot-synthetic.jar", b"synthetic")

    def test_accepts_expected_boot_archive_structure(self):
        self.fixture()
        validate(self.jar)

    def test_rejects_missing_or_empty_artifact(self):
        with self.assertRaises(ValueError):
            validate(self.jar)
        self.jar.touch()
        with self.assertRaises(ValueError):
            validate(self.jar)

    def test_rejects_non_zip(self):
        self.jar.write_bytes(b"not a jar")
        with self.assertRaises(ValueError):
            validate(self.jar)

    def test_rejects_wrong_entrypoint(self):
        self.fixture(manifest=MANIFEST.replace("PricingApplicationKt", "OtherApplicationKt"))
        with self.assertRaises(ValueError):
            validate(self.jar)

    def test_rejects_missing_pricing_class(self):
        self.fixture(classes=CLASSES[:-1])
        with self.assertRaises(ValueError):
            validate(self.jar)
