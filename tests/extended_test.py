# -*- coding: utf-8 -*-
"""Extended verification tests for new enhancements (runs after api_test.py on fresh or live DB)."""
import os, json, urllib.error, urllib.parse, urllib.request

BASE = os.environ.get("API_BASE", "http://127.0.0.1:8080/api")
passed = 0
failed = 0

def call(method, path, token=None, body=None, params=None):
    url = BASE + path
    if params:
        url += "?" + urllib.parse.urlencode(params)
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    if data is not None:
        req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.build_opener(urllib.request.ProxyHandler({})).open(req, timeout=15) as r:
            return r.status, json.loads(r.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8")
        try:
            return e.code, json.loads(raw)
        except Exception:
            return e.code, raw

def expect(name, cond, detail=""):
    global passed, failed
    if cond:
        passed += 1
        print("PASS ", name)
    else:
        failed += 1
        print("FAIL ", name, "|", detail)

def login(u, p):
    _, b = call("POST", "/auth/login", body={"username": u, "password": p})
    return b["data"]["token"]

admin_t = login("admin", "admin123")
m1_t = login("merchant1", "123456")
lx_t = login("user01", "123456")

# 1. Seeded 62 order status logs exist on historical orders
st, b = call("GET", "/admin/orders/1/logs", admin_t)
expect("order 1 has 5 seeded audit logs", st == 200 and b["code"] == 200 and len(b["data"]) == 5, b)
expect("order 1 logs have operatorRole", all(x.get("operatorRole") in (0, 1, 2) for x in b["data"]), b["data"])

# 2. Admin orders include dish items array
st, b = call("GET", "/admin/orders", admin_t, params={"page": 1, "size": 5})
expect("admin orders include items", st == 200 and all(isinstance(r.get("items"), list) and len(r["items"]) > 0 for r in b["data"]["records"]), b)

# 3. Merchant stats today & month non-zero + custom month param + invalid month rejected
st, b = call("GET", "/merchant/stats", m1_t)
d = b["data"]
expect("merchant1 today orders >= 3", int(d["today"]["orderCount"]) >= 3, d["today"])
expect("merchant1 today turnover >= 66", float(d["today"]["turnover"]) >= 66.0, d["today"])
expect("merchant1 current month orders >= 3", int(d["monthSales"]["order_count"]) >= 3, d["monthSales"])
expect("merchant1 selectedMonth present", bool(d.get("selectedMonth")), d)

st, b = call("GET", "/merchant/stats", m1_t, params={"month": "2020-01"})
expect("merchant stats past empty month returns 0", st == 200 and b["code"] == 200 and int(b["data"]["monthSales"]["order_count"]) == 0, b)

st, b = call("GET", "/merchant/stats", m1_t, params={"month": "bad-month"})
expect("merchant stats invalid month rejected", st == 200 and b["code"] == 400, b)

# 4. Phone & email format validation on register / profile
st, b = call("POST", "/auth/register", body={"username": "badphone99", "password": "password1", "phone": "12345"})
expect("register rejects invalid phone", st == 200 and b["code"] == 400, b)

st, b = call("PUT", "/user/info", lx_t, body={"nickname": "张同学", "phone": "not-a-phone", "email": ""})
expect("profile rejects invalid phone", st == 200 and b["code"] == 400, b)

st, b = call("PUT", "/user/info", lx_t, body={"nickname": "张同学", "phone": "13900000001", "email": "invalid-email"})
expect("profile rejects invalid email", st == 200 and b["code"] == 400, b)

print(f"\nEXTENDED_SUMMARY PASSED={passed} FAILED={failed}")
if failed > 0:
    raise SystemExit(1)
