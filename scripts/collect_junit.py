#!/usr/bin/env python3
"""Summarize Surefire XML without publishing JVM properties, test logs or secrets."""
import json, sys
from pathlib import Path
from xml.etree import ElementTree as ET

def collect(directory):
    reports = sorted(Path(directory).glob("TEST-*.xml"))
    if not reports:
        raise ValueError("No JUnit XML reports")
    totals = dict(suites=len(reports), tests=0, failures=0, errors=0, skipped=0)
    for report in reports:
        suite = ET.parse(report).getroot()
        if suite.tag != "testsuite":
            raise ValueError("Unexpected JUnit XML root")
        for key in ("tests", "failures", "errors", "skipped"):
            value = int(suite.attrib[key])
            if value < 0:
                raise ValueError("Negative test count")
            totals[key] += value
        if sum(int(suite.attrib[k]) for k in ("failures", "errors", "skipped")) > int(suite.attrib["tests"]):
            raise ValueError("Inconsistent test counts")
    return totals

if __name__ == "__main__":
    result = collect(sys.argv[1])
    Path(sys.argv[2]).write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
