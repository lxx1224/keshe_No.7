# -*- coding: utf-8 -*-
import json
import os
import threading
import urllib.error
import urllib.request

BASE = os.environ.get("API_BASE", "http://127.0.0.1:8080/api")
USER = "lixin"
PWD = "lixin123"


def call(method, path, token=None, body=None):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    if data is not None:
        req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.build_opener(urllib.request.ProxyHandler({})).open(req, timeout=15) as r:
            return r.status, json.loads(r.read().decode())
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read().decode())


status, body = call("POST", "/auth/login", body={"username": USER, "password": PWD})
if status != 200 or body.get("code") != 200:
    print("login failed", body)
    raise SystemExit(1)
token = body["data"]["token"]
addr = call("GET", "/address/list", token)[1]["data"][0]["id"]
before = len(call("GET", "/order/my", token)[1]["data"])
call("DELETE", "/cart/clear", token)
print("add cart:", call("POST", "/cart", token, {"dishId": 5, "quantity": 1})[1])
barrier = threading.Barrier(2)
results = []


def worker():
    barrier.wait()
    results.append(call("POST", "/order", token, {
        "merchantId": 1, "addressId": addr, "remark": "并发重复下单测试", "payMethod": 2}))


threads = [threading.Thread(target=worker) for _ in range(2)]
[t.start() for t in threads]
[t.join() for t in threads]
after = len(call("GET", "/order/my", token)[1]["data"])
print("before orders:", before, "after:", after)
for st, bd in results:
    print("result http=%s code=%s msg=%s" % (st, bd.get("code"), bd.get("msg")))
if after - before >= 2 and sum(1 for st, bd in results if bd.get("code") == 200) >= 2:
    print("BUG   two concurrent create-order requests from one cart both succeeded")
else:
    print("OK    duplicate create-order was prevented or only one succeeded")
