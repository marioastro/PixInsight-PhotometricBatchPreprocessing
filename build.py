from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import hashlib, re, datetime, xml.etree.ElementTree as ET

root = Path(__file__).resolve().parent
name = "PhotometricBatchPreprocessing"
main = root / (name + ".js")
source = main.read_text()
version = re.search(r'const VERSION="([0-9.]+)"', source)[1]
runtime = [main, main.with_suffix(".png")] + [root / f for f in re.findall(r'^#include "([^"]+)"', source, re.M)]
package = root / f"{name}-v{version}.zip"
with ZipFile(package, "w", ZIP_DEFLATED) as z:
    for f in runtime:
        z.write(f, "PBPP/" + f.name)
with ZipFile(package) as z:
    assert z.testzip() is None
    for f in runtime:
        assert z.read("PBPP/" + f.name) == f.read_bytes()
digest = hashlib.sha1(package.read_bytes()).hexdigest()
xml = f'''<?xml version="1.0" encoding="UTF-8"?>
<xri version="1.0" xmlns="http://www.pixinsight.com/xri">
  <description>
    <p>PhotometricBatchPreprocessing by Mario Sandri</p>
    <p>https://www.astronomiavallidelnoce.it</p>
  </description>
  <platform os="all" arch="noarch" version="1.9.6:2.0.0">
    <package fileName="{package.name}" sha1="{digest}" type="script" releaseDate="{datetime.date.today():%Y%m%d}">
      <title>PhotometricBatchPreprocessing {version} Alpha</title>
      <description>
        <p>Linear stacking, plate solving and FITS conversion for differential photometry. Tested on Windows with PixInsight 1.9.6. Experimental software.</p>
      </description>
    </package>
  </platform>
</xri>
'''
for filename in ("updates.xri", "index.xri"):
    path = root / filename
    path.write_text(xml, encoding="utf-8")
    entry = ET.parse(path).find(".//{*}package")
    assert hashlib.sha1((root / entry.get("fileName")).read_bytes()).hexdigest() == entry.get("sha1")
print(package.name, len(runtime), digest)
