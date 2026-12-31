#!/usr/bin/env python3
"""Create auditable risk matrix from archived Trivy reports and dated FIRST/CISA snapshots."""
import argparse,csv,json
from pathlib import Path

def create(reports, epss_path, kev_path, out):
    epss_doc=json.loads(epss_path.read_text(encoding="utf-8-sig"))
    kev_doc=json.loads(kev_path.read_text(encoding="utf-8-sig"))
    epss={item["cve"]:item for item in epss_doc["data"]}
    kev={item["cveID"]:item for item in kev_doc["vulnerabilities"]}
    rows=[]
    for name in ("dependances.json","image.json"):
        data=json.loads((reports/name).read_text(encoding="utf-8-sig"))
        for target in data["Results"]:
            for vuln in target.get("Vulnerabilities") or []:
                key=vuln["VulnerabilityID"]; severity=vuln["Severity"]
                score=epss.get(key,{})
                cvss_values=vuln.get("CVSS") or {}
                source=vuln.get("SeveritySource")
                source=source if source in cvss_values else next((k for k in ("nvd","redhat","debian") if k in cvss_values),None)
                cvss=(cvss_values.get(source,{}) if source else {})
                version="V3" if "V3Score" in cvss else ("V4" if "V4Score" in cvss else "V2")
                cvss_score=cvss.get(version+"Score","")
                fixed=vuln.get("FixedVersion") or ""
                known=key in kev
                priority="P1" if known or severity in ("HIGH","CRITICAL") else ("P2" if severity in ("MEDIUM","UNKNOWN") else "P3")
                recommendation=("Update to documented fixed version and retest" if fixed else "Monitor vendor advisory; evaluate exposure; mitigate or replace affected package if feasible")
                rows.append(dict(report=name,target=target.get("Target",""),cve=key,package=vuln["PkgName"],installed=vuln.get("InstalledVersion",""),fixed=fixed,status=vuln.get("Status",""),severity=severity,cvss=cvss_score,cvss_version=version if cvss_score!="" else "",cvss_source=source or "",epss=score.get("epss",""),epss_percentile=score.get("percentile",""),epss_date=score.get("date",""),kev="listed" if known else ("not listed in snapshot" if key.startswith("CVE-") else "not applicable"),kev_catalog_date=kev_doc.get("dateReleased",""),priority=priority,remediation=recommendation,advisory=vuln.get("PrimaryURL","")))
    rows.sort(key=lambda r:(r["priority"],r["cve"],r["package"],r["report"]))
    cols=["report","target","cve","package","installed","fixed","status","severity","cvss","cvss_version","cvss_source","epss","epss_percentile","epss_date","kev","kev_catalog_date","priority","remediation","advisory"]
    with out.open("w",encoding="utf-8",newline="") as f:
        writer=csv.DictWriter(f,fieldnames=cols);writer.writeheader();writer.writerows(rows)
    return {"rows":len(rows),"unique_cves":len(set(r["cve"] for r in rows)),"epss_matched":len(set(r["cve"] for r in rows if r["epss"]!="")),"kev_listed":len(set(r["cve"] for r in rows if r["kev"]=="listed")),"severity":{s:sum(r["severity"]==s for r in rows) for s in ("CRITICAL","HIGH","MEDIUM","LOW","UNKNOWN")}}

if __name__=="__main__":
    parser=argparse.ArgumentParser()
    parser.add_argument("reports",type=Path);parser.add_argument("epss",type=Path);parser.add_argument("kev",type=Path);parser.add_argument("output",type=Path)
    a=parser.parse_args()
    print(json.dumps(create(a.reports,a.epss,a.kev,a.output),indent=2))
