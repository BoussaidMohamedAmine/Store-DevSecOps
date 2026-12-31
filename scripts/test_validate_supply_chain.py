"""Synthetic fixtures, no application execution or network."""
import json, tempfile, unittest
from pathlib import Path
from validate_supply_chain import evaluate, sha

class GateTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory()
        self.root=Path(self.temp.name)
        self.write("junit-summary.json",{"suites":1,"tests":20,"failures":0,"errors":0,"skipped":0})
        self.write("semgrep.json",{"results":[],"errors":[],"paths":{"scanned":["src/Demo.java"]}})
        self.write("gitleaks.json",[])
        self.java={"Target":"Java","Type":"jar","Class":"lang-pkgs","Packages":[{"Name":"demo"}]}
        self.os={"Target":"OS","Type":"debian","Class":"os-pkgs","Packages":[{"Name":"demo-os"}]}
        for f in ("dependances.json","sbom-jar-vuln.json"):
            self.write(f,{"SchemaVersion":2,"Results":[self.java]})
        for f in ("image.json","sbom-image-vuln.json"):
            self.write(f,{"SchemaVersion":2,"Results":[self.java,self.os]})
        self.write("dockerfile.json",{"SchemaVersion":2,"Results":[{"Target":"Dockerfile","Type":"dockerfile"}]})
        for f in ("sbom-jar.cdx.json","sbom-image.cdx.json"):
            self.write(f,{"bomFormat":"CycloneDX","specVersion":"1.6","components":[{"name":"demo","purl":"pkg:maven/demo/demo@1"},{"name":"os","purl":"pkg:deb/debian/demo@1"}]})
        (self.root/"shop.jar").write_bytes(b"synthetic candidate")
        h=sha(self.root/"shop.jar")
        self.write("candidate.json",{"jar_sha256":h,"image_jar_sha256":h,"image_id":"sha256:"+"a"*64})
    def tearDown(self):
        self.temp.cleanup()
    def write(self,name,obj):
        (self.root/name).write_text(json.dumps(obj),encoding="utf-8")
    def block(self):
        self.assertEqual(evaluate(self.root)["decision"],"BLOCK")
    def test_good(self): self.assertEqual(evaluate(self.root)["decision"],"PASS")
    def test_missing_report(self):
        (self.root/"semgrep.json").unlink(); self.block()
    def test_malformed(self):
        (self.root/"gitleaks.json").write_text("{"); self.block()
    def test_empty_inventory(self):
        self.write("dependances.json",{"SchemaVersion":2,"Results":[]}); self.block()
    def test_invalid_packages_type(self):
        self.write("dependances.json",{"SchemaVersion":2,"Results":[{"Target":"Java","Type":"jar","Packages":{"bad":"shape"}}]}); self.block()
    def test_invalid_vulnerability_type(self):
        self.java["Vulnerabilities"]={}; self.write("dependances.json",{"SchemaVersion":2,"Results":[self.java]}); self.block()
    def test_missing_java(self):
        self.write("image.json",{"SchemaVersion":2,"Results":[self.os]}); self.block()
    def test_missing_os(self):
        self.write("image.json",{"SchemaVersion":2,"Results":[self.java]}); self.block()
    def test_empty_sbom(self):
        self.write("sbom-jar.cdx.json",{"bomFormat":"CycloneDX","specVersion":"1.6","components":[]}); self.block()
    def test_empty_semgrep_scope(self):
        self.write("semgrep.json",{"results":[],"errors":[],"paths":{"scanned":[]}}); self.block()
    def test_failed_junit(self):
        self.write("junit-summary.json",{"suites":1,"tests":20,"failures":1,"errors":0,"skipped":0}); self.block()
    def test_sast_error(self):
        self.write("semgrep.json",{"results":[{"extra":{"severity":"ERROR"}}],"errors":[],"paths":{"scanned":["demo"]}}); self.block()
    def test_secrets(self):
        self.write("gitleaks.json",[{"RuleID":"synthetic"}]); self.block()
    def test_fixable_high(self):
        self.java["Vulnerabilities"]=[{"VulnerabilityID":"DEMO","PkgName":"demo","Severity":"HIGH","FixedVersion":"2"}]
        self.write("image.json",{"SchemaVersion":2,"Results":[self.java,self.os]}); self.block()
    def test_unfixed_image_remains_visible(self):
        self.os["Vulnerabilities"]=[{"VulnerabilityID":"DEMO","PkgName":"os","Severity":"HIGH","Status":"affected"}]
        self.write("image.json",{"SchemaVersion":2,"Results":[self.java,self.os]})
        result=evaluate(self.root)
        self.assertEqual(result["decision"],"PASS"); self.assertTrue(result["warnings"])
    def test_unfixed_dependency_blocks(self):
        self.java["Vulnerabilities"]=[{"VulnerabilityID":"DEMO","PkgName":"demo","Severity":"HIGH","Status":"affected"}]
        self.write("dependances.json",{"SchemaVersion":2,"Results":[self.java]}); self.block()
    def test_tampered_jar(self):
        (self.root/"shop.jar").write_bytes(b"modified"); self.block()
    def test_missing_scan(self):
        (self.root/"sbom-image-vuln.json").unlink(); self.block()
    def test_blocking_config(self):
        self.write("dockerfile.json",{"SchemaVersion":2,"Results":[{"Target":"Dockerfile","Type":"dockerfile","Misconfigurations":[{"Severity":"HIGH","Status":"FAIL"}]}]}); self.block()
if __name__=="__main__":
    unittest.main()
