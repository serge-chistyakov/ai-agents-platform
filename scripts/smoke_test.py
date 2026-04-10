#!/usr/bin/env python3
"""
Smoke test for AI Agent Platform.
Requires the app to be running on localhost:8080.

Usage:
    python3 scripts/smoke_test.py
"""
import urllib.request
import json
import sys

BASE = "http://localhost:8080"
TENANT = "00000000-0000-0000-0000-000000000001"

PASS = "\033[32mPASS\033[0m"
FAIL = "\033[31mFAIL\033[0m"

errors = []


def req(method, path, body=None):
    url = BASE + path
    data = json.dumps(body).encode() if body else None
    r = urllib.request.Request(url, data=data, method=method,
        headers={"Content-Type": "application/json", "X-Tenant-ID": TENANT})
    try:
        with urllib.request.urlopen(r) as resp:
            raw = resp.read().decode()
            try:
                return resp.status, json.loads(raw) if raw else {}
            except Exception:
                return resp.status, raw
    except urllib.error.HTTPError as e:
        raw = e.read().decode()
        try:
            return e.code, json.loads(raw)
        except Exception:
            return e.code, raw


def check(label, condition, detail=""):
    if condition:
        print(f"  [{PASS}] {label}")
    else:
        print(f"  [{FAIL}] {label}" + (f": {detail}" if detail else ""))
        errors.append(label)


# Health
print("=== Health ===")
status, body = req("GET", "/actuator/health")
check("GET /actuator/health -> 200", status == 200)
check("status=UP", body.get("status") == "UP")

# Swagger
print("\n=== Swagger UI ===")
status, _ = req("GET", "/swagger-ui/index.html")
check("GET /swagger-ui/index.html -> 200", status == 200)

# Model Providers CRUD
print("\n=== Model Providers ===")
status, prov = req("POST", "/api/v1/model-providers", {
    "name": "Smoke Test OpenAI", "type": "OPENAI",
    "apiKey": "sk-test-key", "defaultModel": "gpt-4o-mini"
})
check("POST /model-providers -> 201", status == 201, prov)
pid = prov.get("id") if status == 201 else None

if pid:
    status, listed = req("GET", "/api/v1/model-providers")
    check("GET /model-providers -> 200", status == 200)
    check("provider appears in list", any(p["id"] == pid for p in listed) if isinstance(listed, list) else False)

# Agents CRUD
print("\n=== Agents ===")
if pid:
    status, agent = req("POST", "/api/v1/agents", {
        "name": "Smoke Test Agent", "description": "automated smoke test",
        "modelProviderId": pid, "modelName": "gpt-4o-mini"
    })
    check("POST /agents -> 201", status == 201, agent)
    aid = agent.get("id") if status == 201 else None

    if aid:
        status, updated = req("PUT", f"/api/v1/agents/{aid}", {
            "name": "Smoke Test Agent Updated", "modelName": "gpt-4o-mini"
        })
        check("PUT /agents/{id} -> 200", status == 200, updated)
        check("name updated", updated.get("name") == "Smoke Test Agent Updated" if status == 200 else False)

        status, _ = req("DELETE", f"/api/v1/agents/{aid}")
        check("DELETE /agents/{id} -> 204", status == 204)

        status, listed = req("GET", "/api/v1/agents")
        check("GET /agents -> 200", status == 200)
        check("deleted agent not in list", all(a["id"] != aid for a in listed) if isinstance(listed, list) else False)

# Conversations
print("\n=== Conversations ===")
status, convs = req("GET", "/api/v1/conversations")
check("GET /conversations -> 200", status == 200)
check("response is array", isinstance(convs, list))

# Cleanup
print("\n=== Cleanup ===")
if pid:
    status, _ = req("DELETE", f"/api/v1/model-providers/{pid}")
    check("DELETE /model-providers/{id} -> 204", status == 204)

# Prometheus
print("\n=== Prometheus ===")
status, _ = req("GET", "/actuator/prometheus")
check("GET /actuator/prometheus -> 200", status == 200)

# Summary
print(f"\n{'='*40}")
if errors:
    print(f"FAILED ({len(errors)} check(s)):")
    for e in errors:
        print(f"  - {e}")
    sys.exit(1)
else:
    print("All checks passed.")
