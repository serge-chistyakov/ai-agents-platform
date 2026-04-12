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
import uuid

RUN_ID = str(uuid.uuid4())[:8]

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


# ─── Health ────────────────────────────────────────────────────────────────────
print("=== Health ===")
status, body = req("GET", "/actuator/health")
check("GET /actuator/health -> 200", status == 200)
check("status=UP", body.get("status") == "UP")

# ─── Swagger ───────────────────────────────────────────────────────────────────
print("\n=== Swagger UI ===")
status, _ = req("GET", "/swagger-ui/index.html")
check("GET /swagger-ui/index.html -> 200", status == 200)

# ─── Model Providers CRUD ──────────────────────────────────────────────────────
print("\n=== Model Providers ===")
status, prov = req("POST", "/api/v1/model-providers", {
    "name": f"Smoke Test OpenAI {RUN_ID}", "type": "OPENAI",
    "apiKey": "sk-test-key", "defaultModel": "gpt-4o-mini"
})
check("POST /model-providers -> 201", status == 201, prov)
pid = prov.get("id") if status == 201 else None

if pid:
    status, listed = req("GET", "/api/v1/model-providers")
    check("GET /model-providers -> 200", status == 200)
    check("provider in list", any(p["id"] == pid for p in listed) if isinstance(listed, list) else False)

# ─── Agents CRUD ───────────────────────────────────────────────────────────────
print("\n=== Agents ===")
aid = None
if pid:
    status, agent = req("POST", "/api/v1/agents", {
        "name": f"Smoke Test Agent {RUN_ID}", "description": "automated smoke test",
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

# ─── Knowledge Bases CRUD ──────────────────────────────────────────────────────
print("\n=== Knowledge Bases ===")
status, kb = req("POST", "/api/v1/knowledge-bases", {
    "name": f"Smoke Test KB {RUN_ID}", "description": "automated test"
})
check("POST /knowledge-bases -> 201", status == 201, kb)
kb_id = kb.get("id") if status == 201 else None

if kb_id:
    status, listed = req("GET", "/api/v1/knowledge-bases")
    check("GET /knowledge-bases -> 200", status == 200)
    check("kb in list", any(k["id"] == kb_id for k in listed) if isinstance(listed, list) else False)

    status, doc = req("POST", f"/api/v1/knowledge-bases/{kb_id}/documents", {
        "name": "smoke_test.txt",
        "content": "This is a smoke test document for Phase 2 RAG pipeline.",
        "contentType": "text/plain"
    })
    check("POST /kb/{id}/documents -> 202", status == 202, doc)
    doc_id = doc.get("id") if status == 202 else None

    if doc_id:
        check("doc status=PENDING", doc.get("status") == "PENDING")

        status, docs = req("GET", f"/api/v1/knowledge-bases/{kb_id}/documents")
        check("GET /kb/{id}/documents -> 200", status == 200)
        check("doc in list", any(d["id"] == doc_id for d in docs) if isinstance(docs, list) else False)

        status, _ = req("DELETE", f"/api/v1/knowledge-bases/{kb_id}/documents/{doc_id}")
        check("DELETE /kb/{id}/documents/{id} -> 204", status == 204)

# ─── Tools CRUD ────────────────────────────────────────────────────────────────
print("\n=== Tools ===")
status, tool = req("POST", "/api/v1/tools", {
    "name": f"smoke_weather_{RUN_ID}",
    "description": "Get weather forecast",
    "type": "HTTP_API",
    "definition": {"url": "https://api.example.com/weather", "method": "GET"}
})
check("POST /tools -> 201", status == 201, tool)
tool_id = tool.get("id") if status == 201 else None

if tool_id:
    status, listed = req("GET", "/api/v1/tools")
    check("GET /tools -> 200", status == 200)
    check("tool in list", any(t["id"] == tool_id for t in listed) if isinstance(listed, list) else False)

    if aid:
        status, _ = req("POST", f"/api/v1/agents/{aid}/tools/{tool_id}")
        check("POST /agents/{id}/tools/{tid} -> 204", status == 204)

        status, agent_tools = req("GET", f"/api/v1/agents/{aid}/tools")
        check("GET /agents/{id}/tools -> 200", status == 200)
        check("tool attached to agent", any(t["id"] == tool_id for t in agent_tools) if isinstance(agent_tools, list) else False)

        status, _ = req("DELETE", f"/api/v1/agents/{aid}/tools/{tool_id}")
        check("DELETE /agents/{id}/tools/{tid} -> 204", status == 204)

    status, _ = req("DELETE", f"/api/v1/tools/{tool_id}")
    check("DELETE /tools/{id} -> 204", status == 204)

# ─── MCP Servers ───────────────────────────────────────────────────────────────
print("\n=== MCP Servers ===")
status, servers = req("GET", "/api/v1/mcp/servers")
check("GET /mcp/servers -> 200", status == 200)
check("servers is array", isinstance(servers, list))

# ─── Conversations ─────────────────────────────────────────────────────────────
print("\n=== Conversations ===")
status, convs = req("GET", "/api/v1/conversations")
check("GET /conversations -> 200", status == 200)
check("response is array", isinstance(convs, list))

# ─── System Prompts ────────────────────────────────────────────────────────────
print("\n=== System Prompts ===")
if aid:
    status, prompt = req("POST", f"/api/v1/agents/{aid}/prompts", {
        "name": f"Smoke Test Prompt {RUN_ID}",
        "content": "You are a smoke test assistant."
    })
    check("POST /agents/{id}/prompts -> 201", status == 201, prompt)
    prompt_id = prompt.get("id") if status == 201 else None

    if prompt_id:
        status, active = req("GET", f"/api/v1/agents/{aid}/prompts/active")
        check("GET /agents/{id}/prompts/active -> 200", status == 200)
        check("active prompt is v1", active.get("version") == 1 if status == 200 else False)

        status, listed = req("GET", f"/api/v1/agents/{aid}/prompts")
        check("GET /agents/{id}/prompts -> 200", status == 200)
        check("prompt in list", any(p["id"] == prompt_id for p in listed) if isinstance(listed, list) else False)

        status, v2 = req("PUT", f"/api/v1/agents/{aid}/prompts/{prompt_id}", {
            "name": f"Smoke Test Prompt v2 {RUN_ID}",
            "content": "You are a professional smoke test assistant."
        })
        check("PUT /agents/{id}/prompts/{id} (new version) -> 201", status == 201, v2)
        v2_id = v2.get("id") if status == 201 else None

        if v2_id:
            status, activated = req("POST", f"/api/v1/agents/{aid}/prompts/{v2_id}/activate")
            check("POST /prompts/{id}/activate -> 200", status == 200)
            check("active version is 2", activated.get("version") == 2 if status == 200 else False)

# ─── Studio ────────────────────────────────────────────────────────────────────
print("\n=== Studio UI ===")
status, _ = req("GET", "/studio.html")
check("GET /studio.html -> 200", status == 200)

# ─── Workflows ─────────────────────────────────────────────────────────────────
print("\n=== Workflows ===")
wf_definition = {
    "startNodeId": "delay1",
    "nodes": [
        {"id": "delay1", "type": "DELAY", "config": {"milliseconds": 10}},
        {"id": "merge1", "type": "MERGE", "config": {"keys": ["input"], "outputKey": "result"}}
    ],
    "edges": [
        {"from": "delay1", "to": "merge1"},
        {"from": "merge1", "to": "__END__"}
    ]
}
status, wf = req("POST", "/api/v1/workflows", {
    "name": f"Smoke Test WF {RUN_ID}",
    "description": "automated smoke test",
    "definition": wf_definition
})
check("POST /workflows -> 201", status == 201, wf)
wf_id = wf.get("id") if status == 201 else None

if wf_id:
    status, wf_list = req("GET", "/api/v1/workflows")
    check("GET /workflows -> 200", status == 200)
    check("workflow in list", any(w["id"] == wf_id for w in wf_list) if isinstance(wf_list, list) else False)

    status, exec_resp = req("POST", f"/api/v1/workflows/{wf_id}/execute", {"input": "smoke test input"})
    check("POST /workflows/{id}/execute -> 202", status == 202, exec_resp)
    exec_id = exec_resp.get("id") if status == 202 else None

    if exec_id:
        import time; time.sleep(2)
        status, exec_detail = req("GET", f"/api/v1/workflows/executions/{exec_id}")
        check("GET /workflows/executions/{id} -> 200", status == 200)
        check("execution COMPLETED", exec_detail.get("status") == "COMPLETED" if status == 200 else False)

    status, execs = req("GET", f"/api/v1/workflows/{wf_id}/executions")
    check("GET /workflows/{id}/executions -> 200", status == 200)

# ─── Cleanup ───────────────────────────────────────────────────────────────────
print("\n=== Cleanup ===")
if wf_id:
    status, _ = req("DELETE", f"/api/v1/workflows/{wf_id}")
    check("DELETE /workflows/{id} -> 204", status == 204)

if aid:
    status, _ = req("DELETE", f"/api/v1/agents/{aid}")
    check("DELETE /agents/{id} -> 204", status == 204)

if kb_id:
    status, _ = req("DELETE", f"/api/v1/knowledge-bases/{kb_id}")
    check("DELETE /knowledge-bases/{id} -> 204", status == 204)

if pid:
    status, _ = req("DELETE", f"/api/v1/model-providers/{pid}")
    check("DELETE /model-providers/{id} -> 204", status == 204)

# ─── Prometheus ────────────────────────────────────────────────────────────────
print("\n=== Prometheus ===")
status, _ = req("GET", "/actuator/prometheus")
check("GET /actuator/prometheus -> 200", status == 200)

# ─── Summary ───────────────────────────────────────────────────────────────────
print(f"\n{'='*40}")
if errors:
    print(f"FAILED ({len(errors)} check(s)):")
    for e in errors:
        print(f"  - {e}")
    sys.exit(1)
else:
    print("All checks passed.")
