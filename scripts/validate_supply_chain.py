#!/usr/bin/env python3
"""Evidence gate for Hanout; preserves existing ERROR and HIGH/CRITICAL policies."""
import argparse, hashlib, json, re
from collections import Counter
from pathlib import Path

def require(condition, message):
    if not condition:
        raise ValueError(message)

def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def evaluate(root):
    problems, warnings, metrics, hashes = [], [], {}, {}
    def read(name):
        path = root / name
        data = json.loads(path.read_text(encoding="utf-8-sig"))
        hashes[name] = sha(path)
        return data
    def check(name, callback):
        try:
            callback(read(name))
        except (OSError, ValueError, KeyError, TypeError, AttributeError) as exc:
            problems.append(f"{name}: {exc}")
    def junit(d):
        require(isinstance(d, dict), "invalid summary")
        keys = ("suites", "tests", "failures", "errors", "skipped")
        require(all(type(d.get(k)) is int and d[k] >= 0 for k in keys), "invalid JUnit counts")
        require(d["suites"] > 0 and d["tests"] >= 3, "missing minimum executed tests")
        require(not any(d[k] for k in ("failures", "errors", "skipped")), "failed or skipped tests")
        metrics["junit"] = {k: d[k] for k in keys}
    def semgrep(d):
        require(isinstance(d,dict) and isinstance(d.get("results"),list) and isinstance(d.get("errors"),list), "invalid schema")
        require(isinstance(d.get("paths"),dict) and isinstance(d["paths"].get("scanned"),list) and d["paths"]["scanned"], "no scanned paths")
        require(not d["errors"], "scanner errors")
        severity = Counter(r["extra"]["severity"] for r in d["results"])
        require(all(k in ("ERROR","WARNING","INFO","CRITICAL","HIGH","MEDIUM","LOW","INVENTORY","EXPERIMENT") for k in severity), "unknown severity")
        metrics["sast"] = dict(severity)
        require(not severity["ERROR"], "blocking SAST finding")
    def leaks(d):
        # A JSON array is required; modern Gitleaks reports [] for zero findings.
        require(isinstance(d,list), "expected Gitleaks JSON array")
        metrics["secrets"] = len(d)
        require(not d, "secret findings")
    def trivy(name, image=False, config=False):
        def validate(d):
            require(isinstance(d,dict) and type(d.get("SchemaVersion")) is int, "invalid schema")
            results = d.get("Results")
            require(isinstance(results,list) and results, "missing inventory results")
            require(all(isinstance(t,dict) and isinstance(t.get("Target"),str) and t["Target"] for t in results), "invalid target")
            for target in results:
                for field in ("Packages","Vulnerabilities","Misconfigurations"):
                    value=target.get(field)
                    require(value is None or (isinstance(value,list) and all(isinstance(x,dict) for x in value)), "invalid "+field+" inventory")
            if config:
                require(any(t.get("Type") == "dockerfile" for t in results), "missing Dockerfile target")
                findings = [x for t in results for x in (t.get("Misconfigurations") or []) if x.get("Status") == "FAIL"]
                metrics[name] = {"failures": dict(Counter(x.get("Severity","UNKNOWN") for x in findings))}
                require(all(x.get("Severity") in ("LOW","MEDIUM","INFO") for x in findings), "blocking/unknown config severity")
                return
            packages = sum(len(t.get("Packages") or []) for t in results)
            require(packages > 0, "zero package inventory")
            require(any(t.get("Type") == "jar" and t.get("Packages") for t in results), "missing Java package inventory")
            if image:
                require(any(t.get("Class") == "os-pkgs" and t.get("Packages") for t in results), "missing OS package inventory")
            findings = [v for t in results for v in (t.get("Vulnerabilities") or [])]
            counts = Counter(v.get("Severity","UNKNOWN") for v in findings)
            for v in findings:
                require(v.get("VulnerabilityID") and v.get("PkgName"), "invalid vulnerability identity")
                require(v.get("Severity") in ("UNKNOWN","LOW","MEDIUM","HIGH","CRITICAL"), "invalid severity")
            blocking, unresolved = [], []
            for v in findings:
                if v["Severity"] not in ("HIGH","CRITICAL"):
                    continue
                # Hanout's existing image policy ignores only known unfixed findings.
                if image and not v.get("FixedVersion") and v.get("Status") in ("affected","will_not_fix","fix_deferred","end_of_life"):
                    unresolved.append({"id":v["VulnerabilityID"],"package":v["PkgName"],"severity":v["Severity"],"status":v["Status"]})
                else:
                    blocking.append(v["VulnerabilityID"])
            metrics[name] = {"packages": packages, "severity": dict(counts), "unfixed_high_critical": unresolved}
            if unresolved:
                warnings.append(f"{name}: {len(unresolved)} unfixed HIGH/CRITICAL findings retained for triage, not zero risk")
            require(not blocking, "blocking HIGH/CRITICAL vulnerabilities: " + ", ".join(sorted(set(blocking))))
        check(name, validate)
    def sbom(name):
        def validate(d):
            require(isinstance(d,dict) and d.get("bomFormat") == "CycloneDX" and d.get("specVersion"), "invalid CycloneDX schema")
            components=d.get("components")
            require(isinstance(components,list) and components, "empty components")
            require(all(isinstance(c,dict) and c.get("name") for c in components), "invalid components")
            require(any(c.get("purl","").startswith("pkg:maven/") for c in components), "no Maven purl")
            if "image" in name:
                require(any(c.get("purl","").startswith("pkg:deb/") for c in components), "no Debian purl")
            metrics[name]={"components":len(components),"purls":sum(bool(c.get("purl")) for c in components)}
        check(name, validate)
    check("junit-summary.json", junit)
    check("semgrep.json", semgrep)
    check("gitleaks.json", leaks)
    trivy("dependances.json")
    trivy("dockerfile.json", config=True)
    trivy("image.json", image=True)
    sbom("sbom-jar.cdx.json")
    sbom("sbom-image.cdx.json")
    trivy("sbom-jar-vuln.json")
    trivy("sbom-image-vuln.json", image=True)
    # Gate input artifact hash binds the inspected JAR to the delivered bytes.
    try:
        jar = root / "shop.jar"
        require(jar.is_file() and jar.stat().st_size > 0,"missing candidate JAR")
        hashes["shop.jar"] = sha(jar)
        candidate = read("candidate.json")
        require(candidate.get("jar_sha256") == hashes["shop.jar"], "candidate JAR fingerprint mismatch")
        require(candidate.get("image_jar_sha256") == hashes["shop.jar"], "image does not contain exact tested JAR")
        require(isinstance(candidate.get("image_id"),str) and re.fullmatch(r"sha256:[0-9a-f]{64}",candidate["image_id"]), "missing image digest")
        metrics["image_id"] = candidate["image_id"]
    except (OSError, ValueError, KeyError, TypeError, AttributeError) as exc:
        problems.append(f"candidate: {exc}")
    return {"policy_version":1,"decision":"BLOCK" if problems else "PASS","blocking":problems,"warnings":warnings,"observations":metrics,"sha256":hashes}

if __name__ == "__main__":
    parser=argparse.ArgumentParser()
    parser.add_argument("root",type=Path)
    parser.add_argument("output",type=Path)
    args=parser.parse_args()
    result=evaluate(args.root)
    args.output.write_text(json.dumps(result,indent=2)+"\n",encoding="utf-8")
    print(json.dumps(result,indent=2))
    raise SystemExit(result["decision"] != "PASS")
