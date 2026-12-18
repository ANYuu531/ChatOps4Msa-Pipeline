; Generic pack: any C# repository (ASP.NET Core, .NET workers).
;
; Round 4 (2026-10-27): C# was read with a thin regex surface (rule 40); it now has a
; grammar (tree-sitter-c-sharp) and this pack. IConfiguration reads keep the thin
; surface's contract — the key `A:B` is emitted as `dotnetkey`, and the extractor
; writes the environment spelling `A__B` into `env`, so the merger's env table (from
; appsettings.json and the Compose override) resolves it as before. Added over the
; thin surface: the call sites themselves (HttpClient.BaseAddress / GetAsync /
; AddHttpClient / AddGrpcClient / Refit / MassTransit Host), variable URLs through the
; binding resolver, URL literals, inbound routes and persistence markers.

; ---------- Configuration reads ----------

; Configuration["GrpcSettings:DiscountUrl"]  /  builder.Configuration["X"]  /  config["X"]
((element_access_expression
   expression: (_) @_recv
   subscript: (bracketed_argument_list (argument (string_literal (string_literal_content) @config.dotnetkey))))
 (#match? @_recv "(?i)(configuration|config|settings|conf)$"))

; GetValue<T>("A:B") / GetSection("A:B") / GetRequiredSection("A:B")
((invocation_expression
   function: (member_access_expression name: (generic_name (identifier) @_m))
   arguments: (argument_list . (argument (string_literal (string_literal_content) @config.dotnetkey))))
 (#any-of? @_m "GetValue" "GetRequiredValue"))

((invocation_expression
   function: (member_access_expression name: (identifier) @_m)
   arguments: (argument_list . (argument (string_literal (string_literal_content) @config.dotnetkey))))
 (#any-of? @_m "GetSection" "GetRequiredSection" "GetValue"))

; GetConnectionString("Database") → ConnectionStrings:Database
((invocation_expression
   function: (member_access_expression name: (identifier) @_m)
   arguments: (argument_list . (argument (string_literal (string_literal_content) @config.connstr))))
 (#eq? @_m "GetConnectionString"))

; Environment.GetEnvironmentVariable("X") ?? "default"
((binary_expression
   left: (invocation_expression
     function: (member_access_expression name: (identifier) @_m)
     arguments: (argument_list . (argument (string_literal (string_literal_content) @config.env))))
   right: (string_literal (string_literal_content) @config.envdefault))
 (#eq? @_m "GetEnvironmentVariable"))

((invocation_expression
   function: (member_access_expression name: (identifier) @_m)
   arguments: (argument_list . (argument (string_literal (string_literal_content) @config.env))))
 (#eq? @_m "GetEnvironmentVariable"))

; ---------- Bindings ----------

; var redis = Environment.GetEnvironmentVariable("REDIS_ADDR") ?? "redis:6379"
((variable_declarator
   name: (identifier) @var-binding.name
   (binary_expression
     left: (invocation_expression
       function: (member_access_expression name: (identifier) @_m)
       arguments: (argument_list . (argument (string_literal (string_literal_content) @var-binding.env))))
     right: (string_literal (string_literal_content) @var-binding.envdefault)))
 (#eq? @_m "GetEnvironmentVariable"))

((variable_declarator
   name: (identifier) @var-binding.name
   (invocation_expression
     function: (member_access_expression name: (identifier) @_m)
     arguments: (argument_list . (argument (string_literal (string_literal_content) @var-binding.env)))))
 (#eq? @_m "GetEnvironmentVariable"))

; var s = Configuration["A:B"]  — bound to the configuration key (env spelling A__B)
((variable_declarator
   name: (identifier) @var-binding.name
   (element_access_expression
     expression: (_) @_recv
     subscript: (bracketed_argument_list (argument (string_literal (string_literal_content) @var-binding.dotnetkey)))))
 (#match? @_recv "(?i)(configuration|config|settings|conf)$"))

; var url = "http://…"
((variable_declarator
   name: (identifier) @var-binding.name
   (string_literal (string_literal_content) @var-binding.str))
 (#match? @var-binding.str "^(https?://[^\\s]+|[a-z0-9][a-z0-9.-]*:[0-9]{2,5}(/.*)?)$"))

; ---------- URL literals ----------

((string_literal (string_literal_content) @url.value)
 (#match? @url.value "^https?://"))

; $"http://{host}/x" — the host is a variable
((interpolated_string_expression
   . (interpolation_start)
   . (string_content) @url.scheme
   . (interpolation (identifier) @url.hostref))
 (#match? @url.scheme "^https?://$"))

; ---------- HTTP / gRPC client call sites ----------

; _httpClient.GetAsync("http://…") / PostAsync / GetFromJsonAsync / SendAsync / GetStringAsync
((invocation_expression
   function: (member_access_expression name: (_) @http-client.method)
   arguments: (argument_list . (argument (string_literal (string_literal_content) @http-client.url))))
 (#match? @http-client.method "^(Get|Post|Put|Delete|Patch|Send)[A-Za-z]*Async$")
 (#match? @http-client.url "^https?://"))

((invocation_expression
   function: (member_access_expression name: (_) @http-client.method)
   arguments: (argument_list . (argument (identifier) @http-client.urlref)))
 (#match? @http-client.method "^(Get|Post|Put|Delete|Patch|Send)[A-Za-z]*Async$"))

((invocation_expression
   function: (member_access_expression name: (_) @http-client.method)
   arguments: (argument_list . (argument (interpolated_string_expression
     . (interpolation_start)
     . (string_content) @http-client.scheme
     . (interpolation (identifier) @http-client.hostref)))))
 (#match? @http-client.method "^(Get|Post|Put|Delete|Patch|Send)[A-Za-z]*Async$")
 (#match? @http-client.scheme "^https?://$"))

; c.BaseAddress = new Uri("http://…")  /  o.Address = new Uri(configuration["X"])  /  new Uri(url)
((assignment_expression
   left: (member_access_expression name: (identifier) @http-client.method)
   right: (object_creation_expression
     type: (identifier) @_t
     arguments: (argument_list . (argument (string_literal (string_literal_content) @http-client.url)))))
 (#any-of? @http-client.method "BaseAddress" "Address")
 (#eq? @_t "Uri")
 (#match? @http-client.url "^https?://"))

((assignment_expression
   left: (member_access_expression name: (identifier) @http-client.method)
   right: (object_creation_expression
     type: (identifier) @_t
     arguments: (argument_list . (argument (identifier) @http-client.urlref))))
 (#any-of? @http-client.method "BaseAddress" "Address")
 (#eq? @_t "Uri"))

; Refit: RestService.For<IApi>("http://…")
((invocation_expression
   function: (member_access_expression
     expression: (identifier) @_recv
     name: (generic_name (identifier) @http-client.method))
   arguments: (argument_list . (argument (string_literal (string_literal_content) @http-client.url))))
 (#eq? @_recv "RestService")
 (#eq? @http-client.method "For")
 (#match? @http-client.url "^https?://"))

; MassTransit: cfg.Host("rabbitmq", "/", h => …) — a bare host; cfg.Host(new Uri(…)) is caught by the Uri rules
((invocation_expression
   function: (member_access_expression name: (identifier) @_m)
   arguments: (argument_list . (argument (string_literal (string_literal_content) @config.value))))
 (#eq? @_m "Host")
 (#match? @config.value "^([a-z0-9][a-z0-9.-]*(:[0-9]{2,5})?|[a-z]+://.*)$")
 (#set! config.key "host"))

; ---------- Inbound HTTP endpoints ----------
; [HttpGet("/api/v1/x")] / [Route("api/[controller]")]
((attribute
   name: (identifier) @http-server.verb
   (attribute_argument_list (attribute_argument (string_literal (string_literal_content) @http-server.path))))
 (#match? @http-server.verb "^(HttpGet|HttpPost|HttpPut|HttpDelete|HttpPatch|Route)$"))

; ---------- Persistence (Entity Framework / Marten / Dapper connection setup) ----------
((invocation_expression
   function: (member_access_expression name: (generic_name (identifier) @persistence.marker)))
 (#any-of? @persistence.marker "AddDbContext" "AddDbContextPool" "AddDbContextFactory" "AddMarten"))

((invocation_expression
   function: (member_access_expression name: (identifier) @persistence.marker))
 (#any-of? @persistence.marker "UseSqlServer" "UseNpgsql" "UseMySql" "UseMySQL" "UseSqlite" "UseMongoDB" "UseCosmos" "AddMarten" "AddStackExchangeRedisCache"))

((class_declaration (base_list (identifier) @persistence.marker))
 (#match? @persistence.marker "DbContext$"))

; ---------- What an endpoint's handler reads from the request ----------
; [FromQuery] string amount / [FromForm] string amount / [FromHeader] string id
((parameter
   (attribute_list (attribute name: (identifier) @http-input.source))
   name: (identifier) @http-input.name)
 (#any-of? @http-input.source "FromQuery" "FromForm" "FromHeader"))

; [FromBody] Transaction tx  -- the fields are the type's
((parameter
   (attribute_list (attribute name: (identifier) @http-input.source))
   type: (identifier) @http-input.type)
 (#eq? @http-input.source "FromBody"))

; An [ApiController] binds a complex parameter of a writing action from the body without
; an attribute:  [HttpPost] public IActionResult Pay(Transaction tx)
((method_declaration
   (attribute_list (attribute name: (identifier) @_verb))
   parameters: (parameter_list
     (parameter . type: (identifier) @http-input.type)))
 (#match? @_verb "^Http(Post|Put|Patch)$")
 (#set! http-input.source "body"))

; Request.Form["amount"] / Request.Query["q"] / Request.Headers["X-Id"]
((element_access_expression
   expression: (member_access_expression
     expression: (identifier) @_req
     name: (identifier) @http-input.source)
   subscript: (bracketed_argument_list
     (argument (string_literal (string_literal_content) @http-input.name))))
 (#match? @_req "^(Request|request|req)$")
 (#any-of? @http-input.source "Form" "Query" "Headers" "Cookies"))

; The fields of a declared type: properties of a class, parameters of a record
(class_declaration
  name: (identifier) @in-type.type
  body: (declaration_list (property_declaration name: (identifier) @in-type.name)))

(record_declaration
  name: (identifier) @in-type.type
  (parameter_list (parameter name: (identifier) @in-type.name)))

; [HttpPost] public IActionResult Save(…)  -- no template of its own: the class's route
((method_declaration
   (attribute_list (attribute name: (identifier) @http-server.verb .)))
 (#match? @http-server.verb "^Http(Get|Post|Put|Delete|Patch)$")
 (#set! http-server.path ""))

; [Route("api/[controller]")] public class OrdersController
((class_declaration
   (attribute_list
     (attribute
       name: (identifier) @_ann
       (attribute_argument_list (attribute_argument (string_literal (string_literal_content) @in-prefix.path)))))
   name: (identifier) @in-prefix.class)
 (#eq? @_ann "Route"))

; ---------- What a read field is used as ----------
; The variable a field's value is assigned to says what the handler takes it for:
;   recipient = request.form['account_num']   ->  account_num, used as "recipient"
; A name alone (account_num) does not say whose account it is; the source does.

((variable_declarator
   name: (identifier) @http-input.as
   (element_access_expression
     expression: (member_access_expression
       expression: (identifier) @_req
       name: (identifier) @http-input.source)
     subscript: (bracketed_argument_list
       (argument (string_literal (string_literal_content) @http-input.name)))))
 (#match? @_req "^(Request|request|req)$")
 (#any-of? @http-input.source "Form" "Query" "Headers" "Cookies"))

; ---------- Function extents (RouteReach) ----------
; Where each function starts and ends, so a line can be attributed to the function it sits
; in and a route to its handler. The whole node is captured only for its extent; the text
; is not kept.
(method_declaration name: (identifier) @fn-span.name) @fn-span.body
(constructor_declaration name: (identifier) @fn-span.name) @fn-span.body
(local_function_statement name: (identifier) @fn-span.name) @fn-span.body
