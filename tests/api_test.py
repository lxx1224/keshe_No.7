# -*- coding: utf-8 -*-
"""Course-design API audit. Runs against isolated DB/backend. No third-party deps."""
import json
import os
import time
import urllib.error
import urllib.parse
import urllib.request

BASE = os.environ.get("API_BASE", "http://127.0.0.1:8080/api")
passed = 0
failed = 0
bugs = []
notes = []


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
        with urllib.request.build_opener(urllib.request.ProxyHandler({})).open(req, timeout=15) as resp:
            raw = resp.read().decode("utf-8")
            return resp.status, (json.loads(raw) if raw else None)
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
        print("PASS  " + name)
    else:
        failed += 1
        print("FAIL  " + name + (" | " + str(detail) if detail else ""))


def expect_ok(name, res):
    status, body = res
    expect(name, status == 200 and isinstance(body, dict) and body.get("code") == 200,
           "http=%s body=%s" % (status, body))
    return body.get("data") if isinstance(body, dict) else None


def expect_fail(name, res, code=400):
    status, body = res
    ok = status == 200 and isinstance(body, dict) and body.get("code") == code
    expect(name, ok, "http=%s body=%s" % (status, body))


def login(username, password):
    status, body = call("POST", "/auth/login", body={"username": username, "password": password})
    if status == 200 and body.get("code") == 200:
        return body["data"]["token"], body["data"]["user"]
    return None, body


def login_ok(name, username, password):
    token, user = login(username, password)
    expect(name, token is not None, user)
    return token, user


def get(path, token=None, params=None):
    return call("GET", path, token, params=params)


def post(path, token=None, body=None):
    return call("POST", path, token, body=body)


def put(path, token=None, body=None, params=None):
    return call("PUT", path, token, body=body, params=params)


def delete(path, token=None):
    return call("DELETE", path, token)


# ---------------------------------------------------------------- auth
print("\n== AUTH ==")
admin_t, admin_u = login_ok("admin login", "admin", "admin123")
m1_t, m1_u = login_ok("merchant1 login", "merchant1", "123456")
m2_t, m2_u = login_ok("merchant2 login", "merchant2", "123456")
lx_t, lx_u = login_ok("user01 login", "user01", "123456")
u1_t, u1_u = login_ok("user1 login", "user1", "123456")
u2_t, u2_u = login_ok("user2 login", "user2", "123456")

expect_fail("wrong password rejected", call("POST", "/auth/login", body={"username": "user01", "password": "bad"}))
expect_fail("unknown user rejected", call("POST", "/auth/login", body={"username": "nobody_xyz", "password": "123456"}))
expect_fail("missing password rejected", call("POST", "/auth/login", body={"username": "user01"}))
expect("password never returned", all(
    (login(u, p)[1] or {}).get("password") is None
    for u, p in [("admin", "admin123"), ("user01", "123456"), ("merchant1", "123456")]))

suffix = str(int(time.time()))[-8:]
new_user = "stu" + suffix
new_pwd = "test123456"
expect_ok("register new customer", post("/auth/register", body={
    "username": new_user, "password": new_pwd, "nickname": "测试学生", "phone": "13700137000"}))
expect_fail("duplicate username rejected", post("/auth/register", body={
    "username": new_user, "password": new_pwd}))
expect_fail("short username rejected", post("/auth/register", body={"username": "ab", "password": "123456"}))
expect_fail("short password rejected", post("/auth/register", body={"username": "abc" + suffix, "password": "123"}))
stu_t, stu_u = login_ok("new customer login", new_user, new_pwd)

status, _ = get("/cart/list", lx_t[:-2] + "xx")
expect("tampered token rejected", status == 401, status)
status, _ = get("/cart/list")
expect("no token rejected", status == 401, status)
expect("customer blocked from admin", call("GET", "/admin/stats", lx_t)[0] == 403)
expect("merchant blocked from admin", call("GET", "/admin/stats", m1_t)[0] == 403)
expect("customer blocked from merchant", call("GET", "/merchant/stats", lx_t)[0] == 403)
expect("admin blocked from merchant", call("GET", "/merchant/stats", admin_t)[0] == 403)
expect_fail("SQL injection login rejected", call("POST", "/auth/login", body={
    "username": "admin' OR '1'='1", "password": "x"}))

# ---------------------------------------------------------------- public
print("\n== PUBLIC ==")
merchants = expect_ok("home merchant list", get("/home/merchants"))
expect("4 merchants listed", len(merchants) == 4, len(merchants))
expect("merchant phone hidden publicly", all(m.get("phone") is None for m in merchants))
expect("merchants sorted by rating desc", [m["rating"] for m in merchants] == sorted(
    [m["rating"] for m in merchants], reverse=True))
res = expect_ok("search merchant by category", get("/home/merchants", params={"keyword": "奶茶"}))
expect("search returns 1", len(res) == 1 and res[0]["id"] == 2, res)
res = expect_ok("search no result", get("/home/merchants", params={"keyword": "不存在"}))
expect("search empty", res == [])
expect_ok("merchant detail", get("/home/merchants/1"))
expect_fail("unknown merchant detail rejected", get("/home/merchants/9999"))
dishes = expect_ok("merchant dishes", get("/home/merchants/1/dishes"))
expect("7 dishes merchant1", len(dishes) == 7, len(dishes))
expect("only on-sale dishes", all(d["status"] == 1 for d in dishes))
cats = expect_ok("merchant categories", get("/home/merchants/1/categories"))
expect("3 categories merchant1", len(cats) == 3, len(cats))
reviews = expect_ok("merchant reviews", get("/home/merchants/1/reviews"))
expect("reviews have nickname", len(reviews) == 3 and all(r.get("nickname") for r in reviews), reviews)
res = expect_ok("dish keyword search", get("/home/merchants/1/dishes", params={"keyword": "饭"}))
expect("dish keyword filters", len(res) == 3, [d["name"] for d in res])

# ---------------------------------------------------------------- profile + address
print("\n== PROFILE / ADDRESS ==")
info = expect_ok("user info", get("/user/info", lx_t))
expect("user01 balance 52", float(info["balance"]) == 52.0, info)
expect("info password null", info.get("password") is None)
expect_ok("update profile", put("/user/info", lx_t, {
    "nickname": "张同学测试", "phone": "13900000001", "email": "user01@test.cn"}))
info = expect_ok("profile persisted", get("/user/info", lx_t))
expect("nickname updated", info["nickname"] == "张同学测试" and info["email"] == "user01@test.cn", info)
expect_ok("restore profile", put("/user/info", lx_t, {
    "nickname": "张同学", "phone": "13900000001", "email": ""}))

addrs = expect_ok("address list", get("/address/list", lx_t))
expect("user01 has 2 addresses", len(addrs) == 2, len(addrs))
expect_fail("address empty consignee rejected", post("/address", lx_t, {
    "consignee": "", "phone": "13800138000", "detail": "x"}))
expect_fail("address bad phone rejected", post("/address", lx_t, {
    "consignee": "测试", "phone": "abc", "detail": "x"}))
expect_ok("add address", post("/address", lx_t, {
    "consignee": "测试收货人", "phone": "13800138000", "detail": "测试地址", "isDefault": 1}))
addrs = expect_ok("address list after add", get("/address/list", lx_t))
new_addr = next(a for a in addrs if a["consignee"] == "测试收货人")
expect("new address is only default", sum(1 for a in addrs if a["isDefault"] == 1) == 1 and new_addr["isDefault"] == 1)
expect_ok("update address", put("/address", lx_t, {
    "id": new_addr["id"], "consignee": "测试收货人2", "phone": "13800138000",
    "detail": "测试地址2", "isDefault": 0}))
expect_ok("delete address", delete("/address/" + str(new_addr["id"]), lx_t))
expect_fail("cannot update other user's address", put("/address", lx_t, {
    "id": 3, "consignee": "越权", "phone": "13800138000", "detail": "x"}))
expect_fail("cannot delete other user's address", delete("/address/3", lx_t))

# new user address
expect_ok("student add address", post("/address", stu_t, {
    "consignee": "测试学生", "phone": "13700137000", "detail": "河北大学测试宿舍", "isDefault": 1}))
stu_addrs = expect_ok("student address list", get("/address/list", stu_t))
stu_addr_id = stu_addrs[0]["id"]

# ---------------------------------------------------------------- cart
print("\n== CART ==")
cart = expect_ok("user01 cart", get("/cart/list", lx_t))
expect("user01 2 merchant groups", len(cart) == 2, len(cart))
expect("user01 cart total 47", abs(sum(float(g["total"]) for g in cart) - 47.0) < 0.001, cart)
expect_ok("student cart empty", get("/cart/list", stu_t))
expect_ok("add dish x2", post("/cart", stu_t, {"dishId": 3, "quantity": 2}))
cart = expect_ok("student cart after add", get("/cart/list", stu_t))
item = cart[0]["items"][0]
expect("cart qty 2 and total 36", item["quantity"] == 2 and float(cart[0]["total"]) == 36.0, cart)
expect_ok("add same dish accumulates", post("/cart", stu_t, {"dishId": 3, "quantity": 1}))
cart = expect_ok("cart after accumulate", get("/cart/list", stu_t))
expect("cart qty 3", cart[0]["items"][0]["quantity"] == 3, cart)
cart_id = cart[0]["items"][0]["cartId"]
expect_ok("update cart qty", put("/cart/" + str(cart_id), stu_t, params={"quantity": 4}))
cart = expect_ok("cart after update", get("/cart/list", stu_t))
expect("cart qty 4", cart[0]["items"][0]["quantity"] == 4, cart)
expect_ok("null quantity defaults to 1", post("/cart", stu_t, {"dishId": 5, "quantity": None}))
cart = expect_ok("cart after null qty", get("/cart/list", stu_t))
d5 = next(i for g in cart for i in g["items"] if i["dishId"] == 5)
expect("null qty -> 1", d5["quantity"] == 1, d5)
expect_ok("negative quantity clamps to 1", post("/cart", stu_t, {"dishId": 4, "quantity": -5}))
cart = expect_ok("cart after negative qty", get("/cart/list", stu_t))
d4 = next(i for g in cart for i in g["items"] if i["dishId"] == 4)
expect("negative qty -> 1", d4["quantity"] == 1, d4)
expect_ok("update qty 0 deletes", put("/cart/" + str(cart_id), stu_t, params={"quantity": 0}))
cart = expect_ok("cart after qty0", get("/cart/list", stu_t))
expect("dish3 removed", all(i["dishId"] != 3 for g in cart for i in g["items"]), cart)
expect_fail("add unknown dish rejected", post("/cart", stu_t, {"dishId": 9999, "quantity": 1}))
expect_fail("cannot modify other user's cart", put("/cart/1", stu_t, params={"quantity": 2}))
expect_fail("cannot delete other user's cart", delete("/cart/1", stu_t))

# off-shelf dish cannot be added; trigger clears existing cart rows
expect_ok("merchant off-shelf dish7", put("/merchant/dishes", m1_t, {"id": 7, "status": 0}))
expect_fail("cannot add off-shelf dish", post("/cart", stu_t, {"dishId": 7, "quantity": 1}))
expect_ok("merchant re-list dish7", put("/merchant/dishes", m1_t, {"id": 7, "status": 1}))
expect_ok("admin close merchant4", put("/admin/merchants/4/status", admin_t, params={"status": 0}))
expect_fail("cannot add dish from closed shop", post("/cart", stu_t, {"dishId": 19, "quantity": 1}))
expect_ok("admin reopen merchant4", put("/admin/merchants/4/status", admin_t, params={"status": 1}))
expect_ok("clear student cart", delete("/cart/clear", stu_t))
cart = expect_ok("student cart cleared", get("/cart/list", stu_t))
expect("cart empty after clear", cart == [], cart)

# ---------------------------------------------------------------- order lifecycle
print("\n== ORDER LIFECYCLE ==")
my_orders = expect_ok("user01 my orders", get("/order/my", lx_t))
expect("user01 initial 7 orders", len(my_orders) == 7, len(my_orders))
res = expect_ok("create order merchant1", post("/order", lx_t, {
    "merchantId": 1, "addressId": 1, "remark": "自动化测试", "payMethod": 1}))
order_id = res["id"]
expect("new order total 26 status 0", float(res["totalAmount"]) == 26.0 and res["status"] == 0, res)
cart = expect_ok("cart after order", get("/cart/list", lx_t))
expect("merchant1 cart cleared, merchant2 remains", len(cart) == 1 and cart[0]["merchantId"] == 2, cart)
orders = expect_ok("order list after create", get("/order/my", lx_t))
o = next(x for x in orders if x["id"] == order_id)
expect("order has 2 items and shop name", len(o["items"]) == 2 and o["shopName"] == "张记快餐店", o)
expect("order total equals item sum", abs(sum(float(i["subtotal"]) for i in o["items"]) - float(o["totalAmount"])) < 0.001, o)
expect("order unreviewed", o["reviewed"] is False)
expect_fail("pay with invalid method rejected", post("/order/%s/pay" % order_id, lx_t, {"payMethod": 99}))
orders = expect_ok("order still unpaid after invalid pay", get("/order/my", lx_t))
expect("invalid pay did not change status", next(x for x in orders if x["id"] == order_id)["status"] == 0)
expect_ok("pay order with balance", post("/order/%s/pay" % order_id, lx_t, {"payMethod": 1}))
info = expect_ok("balance after pay", get("/user/info", lx_t))
expect("balance 52-26=26", float(info["balance"]) == 26.0, info)
orders = expect_ok("order status paid", get("/order/my", lx_t))
o = next(x for x in orders if x["id"] == order_id)
expect("status 1 and payTime set", o["status"] == 1 and o["payTime"], o)
expect_fail("double pay rejected", post("/order/%s/pay" % order_id, lx_t, {"payMethod": 1}))
expect_ok("merchant1 accept", post("/merchant/orders/%s/accept" % order_id, m1_t))
expect_fail("merchant2 cannot accept", post("/merchant/orders/%s/accept" % order_id, m2_t))
orders = expect_ok("order status making", get("/order/my", lx_t))
expect("status 2", next(x for x in orders if x["id"] == order_id)["status"] == 2)
expect_fail("cannot confirm before delivery", post("/order/%s/confirm" % order_id, lx_t))
expect_ok("merchant1 deliver", post("/merchant/orders/%s/deliver" % order_id, m1_t))
expect_fail("wrong user cannot confirm", post("/order/%s/confirm" % order_id, u1_t))
expect_ok("user01 confirm", post("/order/%s/confirm" % order_id, lx_t))
orders = expect_ok("order finished", get("/order/my", lx_t))
o = next(x for x in orders if x["id"] == order_id)
expect("status 4 and finishTime", o["status"] == 4 and o.get("finishTime") is not None, o)
expect_fail("review unfinished order rejected", post("/order/14/review", lx_t, {"rating": 5, "content": "x"}))
expect_ok("review finished order", post("/order/%s/review" % order_id, lx_t, {"rating": 5, "content": "自动化评价"}))
expect_fail("duplicate review rejected", post("/order/%s/review" % order_id, lx_t, {"rating": 5, "content": "x"}))
expect_fail("wrong user cannot review", post("/order/%s/review" % order_id, u1_t, {"rating": 5, "content": "x"}))
orders = expect_ok("order reviewed flag", get("/order/my", lx_t))
expect("reviewed true", next(x for x in orders if x["id"] == order_id)["reviewed"] is True)
m = expect_ok("merchant rating after review", get("/home/merchants/1"))
expect("rating recalculated 4.8", float(m["rating"]) == 4.8, m)
dish1 = next(d for d in expect_ok("merchant1 dishes after sale", get("/home/merchants/1/dishes")) if d["id"] == 1)
expect("dish sales incremented to 332", dish1["sales"] == 332, dish1)

# refund path
res = expect_ok("create order merchant2", post("/order", lx_t, {
    "merchantId": 2, "addressId": 1, "remark": "退款测试", "payMethod": 1}))
oid2 = res["id"]
expect_ok("pay merchant2 order", post("/order/%s/pay" % oid2, lx_t, {"payMethod": 1}))
info = expect_ok("balance after second pay", get("/user/info", lx_t))
expect("balance 26-21=5", float(info["balance"]) == 5.0, info)
expect_ok("cancel paid pending order", post("/order/%s/cancel" % oid2, lx_t))
info = expect_ok("balance after refund", get("/user/info", lx_t))
expect("balance refunded to 26", float(info["balance"]) == 26.0, info)
orders = expect_ok("order canceled", get("/order/my", lx_t))
expect("status 5", next(x for x in orders if x["id"] == oid2)["status"] == 5)

# unpaid cancel + no refund
expect_ok("add dish for unpaid order", post("/cart", lx_t, {"dishId": 8, "quantity": 1}))
res = expect_ok("create unpaid order", post("/order", lx_t, {
    "merchantId": 2, "addressId": 1, "payMethod": 2}))
oid3 = res["id"]
expect_ok("cancel unpaid order", post("/order/%s/cancel" % oid3, lx_t))
info = expect_ok("balance unchanged by unpaid cancel", get("/user/info", lx_t))
expect("balance still 26", float(info["balance"]) == 26.0, info)

# cannot cancel after accepted
expect_ok("add dish for cancel-after-accept", post("/cart", lx_t, {"dishId": 8, "quantity": 1}))
res = expect_ok("create order for cancel-after-accept", post("/order", lx_t, {
    "merchantId": 2, "addressId": 1, "payMethod": 1}))
oid4 = res["id"]
expect_ok("pay cancel-after-accept order", post("/order/%s/pay" % oid4, lx_t, {"payMethod": 1}))
expect_ok("merchant2 accept order", post("/merchant/orders/%s/accept" % oid4, m2_t))
expect_fail("cannot cancel making order", post("/order/%s/cancel" % oid4, lx_t))
# cleanup: finish it so data is coherent
expect_ok("merchant2 deliver order", post("/merchant/orders/%s/deliver" % oid4, m2_t))
expect_ok("user01 confirm order", post("/order/%s/confirm" % oid4, lx_t))

# insufficient balance -> transaction rollback
expect_ok("user2 add expensive dish", post("/cart", u2_t, {"dishId": 12, "quantity": 3}))
res = expect_ok("user2 create 54 order", post("/order", u2_t, {
    "merchantId": 2, "addressId": 4, "payMethod": 1}))
oid5 = res["id"]
expect_fail("insufficient balance rejected", post("/order/%s/pay" % oid5, u2_t, {"payMethod": 1}))
orders = expect_ok("user2 order list", get("/order/my", u2_t))
expect("order stays unpaid", next(x for x in orders if x["id"] == oid5)["status"] == 0)
info = expect_ok("user2 balance unchanged", get("/user/info", u2_t))
expect("user2 balance 30", float(info["balance"]) == 30.0, info)
expect_ok("cancel user2 order", post("/order/%s/cancel" % oid5, u2_t))

# invalid address / empty cart / other user's address
expect_fail("create order empty cart", post("/order", lx_t, {
    "merchantId": 3, "addressId": 1, "payMethod": 2}))
expect_ok("add dish for invalid address test", post("/cart", lx_t, {"dishId": 14, "quantity": 1}))
expect_fail("create order with other user's address", post("/order", lx_t, {
    "merchantId": 3, "addressId": 3, "payMethod": 2}))
expect_fail("create order missing merchant", post("/order", lx_t, {"addressId": 1}))
expect_fail("create order missing address", post("/order", lx_t, {"merchantId": 3}))

# closed merchant create order: add cart while open, then close
expect_ok("admin close merchant3", put("/admin/merchants/3/status", admin_t, params={"status": 0}))
expect_fail("create order for closed merchant", post("/order", lx_t, {
    "merchantId": 3, "addressId": 1, "payMethod": 2}))
expect_ok("admin reopen merchant3", put("/admin/merchants/3/status", admin_t, params={"status": 1}))
# clean user01 cart leftovers
expect_ok("clear user01 cart leftovers", delete("/cart/clear", lx_t))

# sales counter is incremented at order creation and rolled back on cancel
before_dishes = expect_ok("merchant1 dishes before cancel-sales test", get("/home/merchants/1/dishes"))
before_sales = next(d["sales"] for d in before_dishes if d["id"] == 2)
expect_ok("student add dish2 for cancel-sales test", post("/cart", stu_t, {"dishId": 2, "quantity": 1}))
res = expect_ok("create order for cancel-sales test", post("/order", stu_t, {
    "merchantId": 1, "addressId": stu_addr_id, "payMethod": 2}))
oid_sales = res["id"]
expect_ok("cancel order for cancel-sales test", post("/order/%s/cancel" % oid_sales, stu_t))
after_dishes = expect_ok("merchant1 dishes after cancel-sales test", get("/home/merchants/1/dishes"))
after_sales = next(d["sales"] for d in after_dishes if d["id"] == 2)
expect("cancel order does not change dish sales", after_sales == before_sales,
       "%s -> %s" % (before_sales, after_sales))

# invalid pay method must be rejected at creation; pay without body still validates stored method
expect_ok("student add cheap dish", post("/cart", stu_t, {"dishId": 5, "quantity": 1}))
expect_fail("create order with invalid payMethod 99", post("/order", stu_t, {
    "merchantId": 1, "addressId": stu_addr_id, "remark": "invalid pay method", "payMethod": 99}))
expect_ok("clear student cart after invalid payMethod", delete("/cart/clear", stu_t))

# ---------------------------------------------------------------- merchant CRUD
print("\n== MERCHANT ==")
stats = expect_ok("merchant stats", get("/merchant/stats", m1_t))
expect("stats keys complete", all(k in stats for k in
       ["today", "pending", "making", "monthSales", "topDishes", "dishCount"]), stats.keys())
expect("topDishes <=5", len(stats["topDishes"]) <= 5)
expect("monthSales has keys", all(k in stats["monthSales"] for k in ["order_count", "total_amount", "finished_count"]), stats["monthSales"])
orders = expect_ok("merchant order list", get("/merchant/orders", m1_t))
expect("merchant only sees own orders", all(o["merchantId"] == 1 for o in orders), orders[:1])
orders = expect_ok("merchant status filter", get("/merchant/orders", m1_t, params={"status": 4}))
expect("merchant filter status 4", all(o["status"] == 4 for o in orders))

expect_ok("add dish", post("/merchant/dishes", m1_t, {
    "name": "自动化测试菜", "categoryId": 1, "price": 9.99, "description": "测试"}))
dishes = expect_ok("merchant dishes", get("/merchant/dishes", m1_t))
new_dish = next(d for d in dishes if d["name"] == "自动化测试菜")
expect("new dish sales 0 status 1", new_dish["sales"] == 0 and new_dish["status"] == 1, new_dish)
expect_fail("add dish with other merchant category", post("/merchant/dishes", m1_t, {
    "name": "越权分类菜", "categoryId": 4, "price": 9.99}))
expect_fail("add dish price 0", post("/merchant/dishes", m1_t, {
    "name": "零价菜", "categoryId": 1, "price": 0}))
expect_fail("add dish blank name", post("/merchant/dishes", m1_t, {
    "name": "  ", "categoryId": 1, "price": 1}))
expect_ok("update dish ignores sales", put("/merchant/dishes", m1_t, {
    "id": new_dish["id"], "name": "自动化测试菜2", "categoryId": 1,
    "price": 12.5, "description": "测试2", "sales": 9999}))
dishes = expect_ok("merchant dishes after update", get("/merchant/dishes", m1_t))
d = next(x for x in dishes if x["id"] == new_dish["id"])
expect("price updated, sales unchanged", float(d["price"]) == 12.5 and d["sales"] == 0, d)
expect_fail("cannot update other merchant dish", put("/merchant/dishes", m1_t, {
    "id": 8, "name": "越权", "categoryId": 4, "price": 1}))
expect_fail("cannot update dish to other merchant category", put("/merchant/dishes", m1_t, {
    "id": new_dish["id"], "categoryId": 4}))

# delete unused dish physically
expect_ok("delete unused dish", delete("/merchant/dishes/" + str(new_dish["id"]), m1_t))
dishes = expect_ok("merchant dishes after delete", get("/merchant/dishes", m1_t))
expect("unused dish gone", all(x["id"] != new_dish["id"] for x in dishes))

# delete dish with history -> soft off
expect_ok("delete dish with history", delete("/merchant/dishes/1", m1_t))
dishes = expect_ok("merchant dishes after soft delete", get("/merchant/dishes", m1_t))
d1 = next(x for x in dishes if x["id"] == 1)
expect("historical dish soft-off", d1["status"] == 0, d1)
expect_ok("restore historical dish", put("/merchant/dishes", m1_t, {"id": 1, "status": 1}))

# delete dish that is in a cart but has no order -> FK bug
expect_ok("add dish for cart-delete test", post("/merchant/dishes", m1_t, {
    "name": "购物车删除测试菜", "categoryId": 1, "price": 3.0}))
dishes = expect_ok("dishes for cart-delete test", get("/merchant/dishes", m1_t))
cart_dish = next(d for d in dishes if d["name"] == "购物车删除测试菜")
expect_ok("student adds test dish to cart", post("/cart", stu_t, {"dishId": cart_dish["id"], "quantity": 1}))
status, body = delete("/merchant/dishes/" + str(cart_dish["id"]), m1_t)
if status == 200 and body.get("code") == 200:
    print("OK    dish in cart deleted without error")
else:
    bugs.append("deleting a dish that only exists in a shopping cart fails with FK error (%s); "
                "deleteDish only checks t_order_item, not t_cart" % (body,))
    print("BUG   deleting cart-only dish failed: %s" % (body,))
expect_ok("clear student cart after delete test", delete("/cart/clear", stu_t))
if status != 200 or body.get("code") != 200:
    expect_ok("delete cart-only dish after clearing cart", delete("/merchant/dishes/" + str(cart_dish["id"]), m1_t))

# categories
expect_ok("add category", post("/merchant/categories", m1_t, {"name": "测试分类", "sort": 99}))
cats = expect_ok("merchant categories", get("/merchant/categories", m1_t))
c = next(x for x in cats if x["name"] == "测试分类")
expect_ok("update category", put("/merchant/categories", m1_t, {"id": c["id"], "name": "测试分类2", "sort": 98}))
expect_fail("delete non-empty category", delete("/merchant/categories/1", m1_t))
expect_ok("delete empty category", delete("/merchant/categories/" + str(c["id"]), m1_t))
expect_fail("cannot update other merchant category", put("/merchant/categories", m1_t, {
    "id": 4, "name": "越权分类"}))

# shop info
shop = expect_ok("merchant shop", get("/merchant/shop", m1_t))
old_shop = {k: shop[k] for k in ["shopName", "shopDesc", "category", "address", "phone", "status"]}
expect_ok("update shop", put("/merchant/shop", m1_t, {
    "shopName": "张记快餐店(测试)", "shopDesc": "测试简介", "category": "快餐便当",
    "address": "测试地址", "phone": "0312-1234567"}))
shop = expect_ok("shop after update", get("/merchant/shop", m1_t))
expect("shop fields updated", shop["shopName"] == "张记快餐店(测试)" and shop["phone"] == "0312-1234567", shop)
expect("shop status initially 1", shop["status"] == 1, shop["status"])
expect_ok("merchant switches shop to rest", put("/merchant/shop", m1_t, {"status": 2}))
shop = expect_ok("shop status after rest", get("/merchant/shop", m1_t))
expect("merchant can set status 2", shop["status"] == 2, shop["status"])
expect_fail("merchant cannot set status 0", put("/merchant/shop", m1_t, {"status": 0}))
expect_fail("blank shop name rejected", put("/merchant/shop", m1_t, {"shopName": "  "}))
expect_ok("restore shop", put("/merchant/shop", m1_t, old_shop))
shop = expect_ok("shop status restored", get("/merchant/shop", m1_t))
expect("shop status restored to 1", shop["status"] == 1, shop["status"])

# ---------------------------------------------------------------- admin
print("\n== ADMIN ==")
stats = expect_ok("admin stats", get("/admin/stats", admin_t))
expect("admin stats keys", all(k in stats for k in
       ["userCount", "merchantCount", "dishCount", "orderCount", "todayOrders", "turnover", "merchants"]), stats.keys())
expect("admin merchant view 4 rows", len(stats["merchants"]) == 4, len(stats["merchants"]))
page = expect_ok("admin merchant page", get("/admin/merchants", admin_t, params={"page": 1, "size": 2}))
expect("merchant pagination total 4", int(page["total"]) == 4 and len(page["records"]) == 2, page)
res = expect_ok("admin merchant search", get("/admin/merchants", admin_t, params={"keyword": "奶茶"}))
expect("merchant search 1", int(res["total"]) == 1, res)
expect_ok("admin disable merchant account", put("/admin/merchants/1/account-status", admin_t, params={"status": 0}))
expect("disabled merchant token rejected", get("/merchant/stats", m1_t)[0] == 401)
expect_fail("disabled merchant cannot login", call("POST", "/auth/login", body={"username": "merchant1", "password": "123456"}))
expect_ok("admin enable merchant account", put("/admin/merchants/1/account-status", admin_t, params={"status": 1}))
m1_t, _ = login_ok("merchant1 re-login", "merchant1", "123456")
expect_ok("admin sets merchant rest", put("/admin/merchants/1/status", admin_t, params={"status": 2}))
expect("merchant status 2 visible", expect_ok("merchant shop status", get("/merchant/shop", m1_t))["status"] == 2)
expect_ok("admin restores merchant open", put("/admin/merchants/1/status", admin_t, params={"status": 1}))
expect_fail("invalid merchant status rejected", put("/admin/merchants/1/status", admin_t, params={"status": 3}))
expect_fail("unknown merchant status rejected", put("/admin/merchants/999/status", admin_t, params={"status": 1}))

page = expect_ok("admin orders page", get("/admin/orders", admin_t, params={"page": 1, "size": 5}))
expect("admin order pagination", len(page["records"]) == 5 and int(page["total"]) >= 15, page["total"])
expect("admin order has shopName", all(r.get("shopName") for r in page["records"]), page["records"][:1])
audit_order = next((r for r in page["records"] if r["id"] >= 16), None)
if audit_order:
    logs = expect_ok("admin order audit logs", get("/admin/orders/%s/logs" % audit_order["id"], admin_t))
    expect("audit log not empty", len(logs) >= 1, logs)
page = expect_ok("admin orders filter", get("/admin/orders", admin_t, params={"status": 4, "size": 50}))
expect("admin order filter status 4", all(o["status"] == 4 for o in page["records"]))
expect_fail("admin orders bad status type", get("/admin/orders", admin_t, params={"status": "abc"}))

page = expect_ok("admin users page", get("/admin/users", admin_t, params={"page": 1, "size": 50}))
expect("admin user list hides passwords", all(u.get("password") is None for u in page["records"]))
res = expect_ok("admin user search", get("/admin/users", admin_t, params={"keyword": "张同学", "size": 50}))
expect("user search finds user01", any(u["username"] == "user01" for u in res["records"]), res)
res = expect_ok("admin user role filter", get("/admin/users", admin_t, params={"role": 0, "size": 50}))
expect("role filter customers only", all(u["role"] == 0 for u in res["records"]))
expect_fail("admin cannot disable admin", put("/admin/users/1/status", admin_t, params={"status": 0}))
expect_fail("admin invalid user status", put("/admin/users/6/status", admin_t, params={"status": 2}))
expect_fail("admin unknown user status", put("/admin/users/999/status", admin_t, params={"status": 0}))
expect_ok("admin disable student", put("/admin/users/%s/status" % stu_u["id"], admin_t, params={"status": 0}))
expect("disabled student token rejected", get("/cart/list", stu_t)[0] == 401)
expect_fail("disabled student cannot login", call("POST", "/auth/login", body={"username": new_user, "password": new_pwd}))
expect_ok("admin enable student", put("/admin/users/%s/status" % stu_u["id"], admin_t, params={"status": 1}))
stu_t, _ = login_ok("student re-login", new_user, new_pwd)

# password change flow on student
expect_fail("wrong old password rejected", put("/user/password", stu_t, {
    "oldPassword": "wrong", "newPassword": "newpass123"}))
expect_fail("short new password rejected", put("/user/password", stu_t, {
    "oldPassword": new_pwd, "newPassword": "123"}))
expect_ok("change password", put("/user/password", stu_t, {
    "oldPassword": new_pwd, "newPassword": "newpass123"}))
expect_fail("old password no longer works", call("POST", "/auth/login", body={
    "username": new_user, "password": new_pwd}))
stu_t, _ = login_ok("login with new password", new_user, "newpass123")
expect_ok("restore password", put("/user/password", stu_t, {
    "oldPassword": "newpass123", "newPassword": new_pwd}))

# ---------------------------------------------------------------- summary
print("\n== SUMMARY ==")
print("PASSED=%d FAILED=%d" % (passed, failed))
for b in bugs:
    print("BUG: " + b)
for n in notes:
    print("NOTE: " + n)
