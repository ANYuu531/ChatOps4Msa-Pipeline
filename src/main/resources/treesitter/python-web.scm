; Framework pack: Python web / messaging (Tier 1)
; Covers requests, httpx, aiohttp, kafka-python / aiokafka, pika.
;
; Note: Python string content is (string (string_content)); an f-string with an
; interpolation yields several children, so only the literal prefix is captured.
; That is the honest result — the interpolated part is not a literal.

; ---------- Synchronous HTTP clients ----------

; requests.get("http://inventory:8000/stock"), httpx.post(...), session.get(...)
; The literal must look like a URL or a path: a verb name or a dict key is not one.
((call
   function: (attribute
     object: (identifier) @_recv
     attribute: (identifier) @http-client.method)
   arguments: (argument_list . (string (string_content) @http-client.url)))
 (#match? @_recv "(?i)(requests|httpx|aiohttp|session|client|http)")
 (#any-of? @http-client.method
   "get" "post" "put" "delete" "patch" "head" "options" "stream")
 (#match? @http-client.url "^(https?://|/)"))

; requests.request("GET", "http://..."): the first positional argument is the HTTP
; method, the URL is the second. Read as the first, "GET" became a service node (2026-10-23).
((call
   function: (attribute
     object: (identifier) @_recv
     attribute: (identifier) @http-client.method)
   arguments: (argument_list . (string) . (string (string_content) @http-client.url)))
 (#match? @_recv "(?i)(requests|httpx|aiohttp|session|client|http)")
 (#eq? @http-client.method "request")
 (#match? @http-client.url "^(https?://|/)"))

; urlopen("http://...")
((call
   function: (identifier) @_f
   arguments: (argument_list . (string (string_content) @http-client.url)))
 (#any-of? @_f "urlopen" "urlretrieve"))

; ---------- HTTP calls whose URL is a variable (resolved by TreeSitterExtractor) ----------
; requests.get(req_url) / requests.get(url=req_url) / requests.get(f"{PREFIX}/path") /
; requests.get(url=f"{PREFIX}/path") / requests.get(PREFIX + "/path"). Only the variable
; name is captured (http-client.urlref); the extractor follows it through the file's own
; assignments to a getenv(...) or a URL literal, so the call site — not the getenv line —
; is where the edge is read from. A reference nothing resolves yields no edge.
((call
   function: (attribute
     object: (identifier) @_recv
     attribute: (identifier) @http-client.method)
   arguments: (argument_list . (identifier) @http-client.urlref))
 (#match? @_recv "(?i)^(requests|httpx|session|client|http)$")
 (#any-of? @http-client.method "get" "post" "put" "delete" "patch" "head" "options"))

((call
   function: (attribute
     object: (identifier) @_recv
     attribute: (identifier) @http-client.method)
   arguments: (argument_list
     (keyword_argument name: (identifier) @_k value: (identifier) @http-client.urlref)))
 (#match? @_recv "(?i)^(requests|httpx|session|client|http)$")
 (#any-of? @http-client.method "get" "post" "put" "delete" "patch" "head" "options")
 (#eq? @_k "url"))

((call
   function: (attribute
     object: (identifier) @_recv
     attribute: (identifier) @http-client.method)
   arguments: (argument_list . (string (interpolation (identifier) @http-client.urlref))))
 (#match? @_recv "(?i)^(requests|httpx|session|client|http)$")
 (#any-of? @http-client.method "get" "post" "put" "delete" "patch" "head" "options"))

((call
   function: (attribute
     object: (identifier) @_recv
     attribute: (identifier) @http-client.method)
   arguments: (argument_list
     (keyword_argument name: (identifier) @_k value: (string (interpolation (identifier) @http-client.urlref)))))
 (#match? @_recv "(?i)^(requests|httpx|session|client|http)$")
 (#any-of? @http-client.method "get" "post" "put" "delete" "patch" "head" "options")
 (#eq? @_k "url"))

((call
   function: (attribute
     object: (identifier) @_recv
     attribute: (identifier) @http-client.method)
   arguments: (argument_list . (binary_operator left: (identifier) @http-client.urlref)))
 (#match? @_recv "(?i)^(requests|httpx|session|client|http)$")
 (#any-of? @http-client.method "get" "post" "put" "delete" "patch" "head" "options"))

; ---------- Kafka ----------

; producer.send("order-created", value=...)
((call
   function: (attribute
     object: (identifier) @_recv
     attribute: (identifier) @_m)
   arguments: (argument_list . (string (string_content) @kafka-produce.topic)))
 (#match? @_recv "(?i)(producer|kafka)")
 (#any-of? @_m "send" "produce" "send_and_wait"))

; KafkaConsumer("order-created", ...) / AIOKafkaConsumer("...")
((call
   function: (identifier) @_f
   arguments: (argument_list . (string (string_content) @kafka-consume.topic)))
 (#match? @_f "(?i)^(aio)?kafkaconsumer$"))

; consumer.subscribe(["order-created"])
((call
   function: (attribute
     object: (identifier) @_recv
     attribute: (identifier) @_m)
   arguments: (argument_list (list (string (string_content) @kafka-consume.topic))))
 (#match? @_recv "(?i)(consumer|kafka)")
 (#eq? @_m "subscribe"))

; ---------- Inbound HTTP endpoints (the service's own API surface) ----------
; @app.get("/items/{id}")  /  @router.post("/orders")  /  @app.route("/cart")

((decorator
   (call
     function: (attribute
       object: (identifier) @_obj
       attribute: (identifier) @http-server.verb)
     arguments: (argument_list . (string (string_content) @http-server.path))))
 (#match? @_obj "(?i)^(app|router|bp|blueprint|api)$")
 (#any-of? @http-server.verb "get" "post" "put" "delete" "patch" "route"))

; ---------- What an endpoint's handler reads from the request ----------
; request.form['amount'] / request.args.get('msg') / request.json['id']
; The field names a route needs are a fact of its source. The traffic generator is
; given them (EntryRoutes) instead of guessing a body that the route answers with 400.

((subscript
   value: (attribute
     object: (identifier) @_req
     attribute: (identifier) @http-input.source)
   subscript: (string (string_content) @http-input.name))
 (#eq? @_req "request")
 (#any-of? @http-input.source "form" "args" "json" "values" "files"))

((call
   function: (attribute
     object: (attribute
       object: (identifier) @_req
       attribute: (identifier) @http-input.source)
     attribute: (identifier) @_m)
   arguments: (argument_list . (string (string_content) @http-input.name)))
 (#eq? @_req "request")
 (#eq? @_m "get")
 (#any-of? @http-input.source "form" "args" "json" "values" "files"))

; FastAPI: def pay(amount: int = Form(...), note: str = Query(None))
((typed_default_parameter
   name: (identifier) @http-input.name
   value: (call function: (identifier) @http-input.source))
 (#any-of? @http-input.source "Form" "Query" "Header" "Cookie" "File" "Body"))

; FastAPI: a body bound to a declared model, on a decorated (route) function:
;   @app.post("/pay")  def pay(req: Payment)
((decorated_definition
   definition: (function_definition
     parameters: (parameters
       (typed_parameter (identifier)
         type: (type (identifier) @http-input.type)))))
 (#set! http-input.source "json"))

; The fields of a declared model:  class Payment(BaseModel):  amount: int
(class_definition
  name: (identifier) @in-type.type
  body: (block
    (expression_statement
      (assignment left: (identifier) @in-type.name type: (type)))))

; ---------- RabbitMQ (pika) ----------

; channel.basic_publish(exchange="orders", routing_key="order.created", body=...)
((call
   function: (attribute attribute: (identifier) @_m)
   arguments: (argument_list
     (keyword_argument
       name: (identifier) @rabbit-produce.attr
       value: (string (string_content) @rabbit-produce.value))))
 (#eq? @_m "basic_publish")
 (#any-of? @rabbit-produce.attr "exchange" "routing_key"))

; channel.basic_consume(queue="order.queue", ...)
((call
   function: (attribute attribute: (identifier) @_m)
   arguments: (argument_list
     (keyword_argument
       name: (identifier) @_k
       value: (string (string_content) @rabbit-consume.queue))))
 (#any-of? @_m "basic_consume" "queue_declare")
 (#eq? @_k "queue"))

; ---------- What a read field is used as ----------
; The variable a field's value is assigned to says what the handler takes it for:
;   recipient = request.form['account_num']   ->  account_num, used as "recipient"
; A name alone (account_num) does not say whose account it is; the source does.

((assignment
   left: (identifier) @http-input.as
   right: (subscript
     value: (attribute object: (identifier) @_req attribute: (identifier) @http-input.source)
     subscript: (string (string_content) @http-input.name)))
 (#eq? @_req "request")
 (#any-of? @http-input.source "form" "args" "json" "values" "files"))

((assignment
   left: (identifier) @http-input.as
   right: (call
     function: (attribute
       object: (attribute object: (identifier) @_req attribute: (identifier) @http-input.source)
       attribute: (identifier) @_m)
     arguments: (argument_list . (string (string_content) @http-input.name))))
 (#eq? @_req "request")
 (#eq? @_m "get")
 (#any-of? @http-input.source "form" "args" "json" "values" "files"))
