# -*- coding: utf-8 -*-
import json
import os
import urllib.error
import urllib.parse
import urllib.request

BASE = os.environ.get("API_BASE", "http://127.0.0.1:8080/api")


def call(method, path, token=None, body=None, params=None):
    url = BASE + path
    if params:
        url += "?" + urllib.parse.urlencode(params)
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    if data is not None:
        req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.build_opener(urllib.request.ProxyHandler({})).open(req, timeout=15) as r:
            return r.status, json.loads(r.read().decode())
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read().decode())


def login(u, p):
    return call("POST", "/auth/login", body={"username": u, "password": p})


admin = login("admin", "admin123")[1]["data"]["token"]
m1 = login("merchant1", "123456")[1]["data"]["token"]
print("disable merchant1 account:", call("PUT", "/admin/merchants/1/account-status", admin, params={"status": 0})[1])
print("old merchant token on /merchant/stats:", call("GET", "/merchant/stats", m1)[0])
print("merchant login while disabled:", login("merchant1", "123456")[1])
print("enable merchant1 account:", call("PUT", "/admin/merchants/1/account-status", admin, params={"status": 1})[1])
print("merchant login after enable:", login("merchant1", "123456")[1]["code"])
