# graph-edit live probe · nashtech-garage/yas

| 情境 | 預期 | 結果 |
|---|---|---|
| 1 · missing edge: kafka-connect → postgres | opens an addition, the evidence lists the Debezium JSON; pick 1 → suggests db → written | PASS |
| 2 · missing edge: storefront-nextjs → storefront (said another way, own evidence pasted) | opens an addition; storefront/.env.production:1 pasted → the line is read, documented → written | PASS |
| 3 · a name that is not on the graph: cart → Stripe API | asks "did you mean … or new"; new → external host → no evidence → written as inferred | PASS |
| 4 · no source given: → tax | asks which service calls tax; the graph is unchanged after cancel | PASS |
| 5 · a question, not an edit | answered as usual, no addition opened, graph unchanged | PASS |
| 6 · a question in the middle of an addition | the second message is answered as a question, with a reminder that the addition is still open; unchanged after cancel | PASS |
| 7 · remove an edge, then undo: cart → product | the confirmation lists the edge's evidence (ProductService.java); one edge fewer after yes; as before after undo | PASS |
| 8 · add an edge, then undo: kafka-connect → postgres | one edge more after it is written; as before after undo | PASS |

8/8 passed

refiner (question-refiner=true): ran on 0 of 28 turns, its rewording was used on 0

model `gpt-4.1-mini` · graph 38 nodes / 92 edges · router T=0.51 · question-refiner=true

## 1 · missing edge: kafka-connect → postgres

_預期：opens an addition, the evidence lists the Debezium JSON; pick 1 → suggests db → written_

**user:** The graph is missing the edge from kafka-connect to postgres, please add it

`graph query plan (llm, router subgraph 0.56 (next path 0.47) unsure edit-like 0.87): [add-edge(kafka-connect, postgres)]`

**bot:**
```
OK — adding an edge `kafka-connect` → `postgres` (the first calls or connects to the second; reply "reverse" if that is backwards).
I searched the repository for `kafka-connect` → `postgres` and found 3 possible trace(s) the analysis did not draw:
1) `kafka/connects/debezium-order.json:6` "database.hostname": "postgres",
   a host/address key whose value is `postgres` · the tool attributes this file to `kafka` · the static layer read this file but drew no such edge
2) `kafka/connects/debezium-product.json:6` "database.hostname": "postgres",
   a host/address key whose value is `postgres` · the tool attributes this file to `kafka` · the static layer read this file but drew no such edge
3) `.env:41` POSTGRES_HOST=postgres
   a host/address key whose value is `postgres` · the static layer read this file but drew no such edge
Reply with the number(s) to use (e.g. 1,2); or paste your own reference (`file:line`, a link or a sentence); or "none".
```
**user:** 1

`(no plan: the edit dialogue took the message)`

**bot:**
```
What kind of edge is it?
1) sync-http (an HTTP/REST call)
2) grpc (a gRPC call)
3) async (through a message broker)
4) db (a database connection)
5) external (a host outside the cluster)
6) startup (start-up order only, not a call)
Suggested from the evidence you chose: db. Reply "ok" to take it, or a number.
```
**user:** ok

`(no plan: the edit dialogue took the message)`

**bot:**
```
Please confirm the change:
• `kafka-connect` → `postgres` · db · confidence documented (repository reference)
• references: kafka/connects/debezium-order.json:6
• marked as a human edit (provenance: human, by probe)
Reply "yes" to write it, "cancel" to drop it, "reverse" to flip the direction.
```
**user:** yes

`(no plan: the edit dialogue took the message)`

**bot:**
```
✅ Added: `kafka-connect` → `postgres` (db, documented)
This report's graph is updated, and the next analysis of this repository applies it again (kept with the repository's human edits). If a runtime run later observes the call, the edge turns solid like any other.
```

**PASS**

## 2 · missing edge: storefront-nextjs → storefront (said another way, own evidence pasted)

_預期：opens an addition; storefront/.env.production:1 pasted → the line is read, documented → written_

**user:** storefront-nextjs actually calls storefront, add that edge

`graph query plan (llm, router path 0.66 (next dependents-of 0.57) unsure edit-like 0.98): [add-edge(storefront-nextjs, storefront)]`

**bot:**
```
OK — adding an edge `storefront-nextjs` → `storefront` (the first calls or connects to the second; reply "reverse" if that is backwards).
I searched the repository for `storefront-nextjs` → `storefront` and found 3 possible trace(s) the analysis did not draw:
1) `storefront/.env.development:1` API_BASE_PATH=http://storefront/api
   an address naming `storefront` · the tool attributes this file to `storefront` · the static layer read this file but drew no such edge
2) `storefront/.env.production:1` API_BASE_PATH=http://storefront/api
   an address naming `storefront` · the tool attributes this file to `storefront` · the static layer read this file but drew no such edge
3) `yaslocal.yaml:32` - host: storefront
   a host/address key whose value is `storefront` · the static layer read this file but drew no such edge
Reply with the number(s) to use (e.g. 1,2); or paste your own reference (`file:line`, a link or a sentence); or "none".
```
**user:** storefront/.env.production:1

`(no plan: the edit dialogue took the message)`

**bot:**
```
I read `storefront/.env.production:1`: `API_BASE_PATH=http://storefront/api` — it names `storefront`, so it counts as a repository reference.
What kind of edge is it?
1) sync-http (an HTTP/REST call)
2) grpc (a gRPC call)
3) async (through a message broker)
4) db (a database connection)
5) external (a host outside the cluster)
6) startup (start-up order only, not a call)
Suggested from the evidence you chose: sync-http. Reply "ok" to take it, or a number.
```
**user:** ok

`(no plan: the edit dialogue took the message)`

**bot:**
```
Please confirm the change:
• `storefront-nextjs` → `storefront` · sync-http · confidence documented (repository reference)
• references: storefront/.env.production:1
• marked as a human edit (provenance: human, by probe)
Reply "yes" to write it, "cancel" to drop it, "reverse" to flip the direction.
```
**user:** yes

`(no plan: the edit dialogue took the message)`

**bot:**
```
✅ Added: `storefront-nextjs` → `storefront` (sync-http, documented)
This report's graph is updated, and the next analysis of this repository applies it again (kept with the repository's human edits). If a runtime run later observes the call, the edge turns solid like any other.
```

**PASS**

## 3 · a name that is not on the graph: cart → Stripe API

_預期：asks "did you mean … or new"; new → external host → no evidence → written as inferred_

**user:** add an edge from cart to Stripe API

`graph query plan (llm, router subgraph 0.40 (next mentioned-only 0.38) unsure edit-like 0.69): [add-edge(cart, Stripe API)]`

**bot:**
```
OK — adding an edge `cart` → `Stripe API` (the first calls or connects to the second; reply "reverse" if that is backwards).
`Stripe API` is not on the graph. Did you mean:
Reply with a number or a node id, or "new" to add `stripe-api` as a node of its own.
```
**user:** new

`(no plan: the edit dialogue took the message)`

**bot:**
```
What is the new node `stripe-api`?
1) service
2) database
3) message broker
4) external host
5) gateway
From its name: service. Reply "ok" to take that, or a number.
```
**user:** 4

`(no plan: the edit dialogue took the message)`

**bot:**
```
I searched the repository for `cart` → `stripe-api` (addresses, host-named keys, the name) and found no trace.
If you have a reference, paste it: `file:line`, a document link, or a sentence; otherwise reply "none" and it is added on your word, at the lowest confidence.
```
**user:** none

`(no plan: the edit dialogue took the message)`

**bot:**
```
OK, no reference: the edge is added on your word, at the lowest confidence (dotted).
What kind of edge is it?
1) sync-http (an HTTP/REST call)
2) grpc (a gRPC call)
3) async (through a message broker)
4) db (a database connection)
5) external (a host outside the cluster)
6) startup (start-up order only, not a call)
Suggested from the target node: sync-http. Reply "ok" to take it, or a number.
```
**user:** ok

`(no plan: the edit dialogue took the message)`

**bot:**
```
Please confirm the change:
• `cart` → `stripe-api` · sync-http · confidence inferred (your word only; drawn dotted)
• new node `stripe-api`（external host）
• references: (none)
• marked as a human edit (provenance: human, by probe)
Reply "yes" to write it, "cancel" to drop it, "reverse" to flip the direction.
```
**user:** yes

`(no plan: the edit dialogue took the message)`

**bot:**
```
✅ Added: `cart` → `stripe-api` (sync-http, inferred)
This report's graph is updated, and the next analysis of this repository applies it again (kept with the repository's human edits). If a runtime run later observes the call, the edge turns solid like any other.
```

**PASS**

## 4 · no source given: → tax

_預期：asks which service calls tax; the graph is unchanged after cancel_

**user:** add an edge to tax

`graph query plan (llm, router subgraph 0.55 (next impact-of 0.52) unsure edit-like 0.89): [add-edge(, tax)]`

**bot:**
```
OK — adding an edge (unspecified) → `tax` (the first calls or connects to the second; reply "reverse" if that is backwards).
Which service calls or connects to `tax`? Reply with its name.
```
**user:** cancel

`(no plan: the edit dialogue took the message)`

**bot:**
```
Cancelled; the graph is unchanged.
```

**PASS**

## 5 · a question, not an edit

_預期：answered as usual, no addition opened, graph unchanged_

**user:** does cart call product?

`graph query plan (router path 1.00 (next dependents-of 0.79)): [path(cart, product)]`

**bot:**
```
Yes, the cart service calls the product service.

- There is a direct edge: cart -> product [sync-http]
- Confidence: documented in code
- Provenance: cart/src/main/java/com/yas/cart/service/ProductService.java:26
- Runtime observed: no (static analysis only)

So this call is declared in the code but was not observed at runtime in this greenfield analysis.
```

**PASS**

## 6 · a question in the middle of an addition

_預期：the second message is answered as a question, with a reminder that the addition is still open; unchanged after cancel_

**user:** The graph is missing the edge from kafka-connect to postgres, please add it

`graph query plan (llm, router subgraph 0.56 (next path 0.47) unsure edit-like 0.87): [add-edge(kafka-connect, postgres)]`

**bot:**
```
OK — adding an edge `kafka-connect` → `postgres` (the first calls or connects to the second; reply "reverse" if that is backwards).
I searched the repository for `kafka-connect` → `postgres` and found 3 possible trace(s) the analysis did not draw:
1) `kafka/connects/debezium-order.json:6` "database.hostname": "postgres",
   a host/address key whose value is `postgres` · the tool attributes this file to `kafka` · the static layer read this file but drew no such edge
2) `kafka/connects/debezium-product.json:6` "database.hostname": "postgres",
   a host/address key whose value is `postgres` · the tool attributes this file to `kafka` · the static layer read this file but drew no such edge
3) `.env:41` POSTGRES_HOST=postgres
   a host/address key whose value is `postgres` · the static layer read this file but drew no such edge
Reply with the number(s) to use (e.g. 1,2); or paste your own reference (`file:line`, a link or a sentence); or "none".
```
**user:** who uses postgres?

`graph query plan (router dependents-of 0.82 (next dependencies-of 0.76)): [dependents-of(postgres)]`

**bot:**
```
There are 16 services that use postgres as a database (all edges are declared in code or docs, none observed at runtime):

- sampledata
- tax
- customer
- inventory
- location
- recommendation
- order
- media
- webhook
- product
- payment
- cart
- promotion
- rating
- identity
- keycloak

Details with confidence and provenance are in the attached file `query-results.md`.

_(add edge kafka-connect -> postgres is still open — answer its question, or reply "cancel".)_
```
**user:** cancel

`(no plan: the edit dialogue took the message)`

**bot:**
```
Cancelled; the graph is unchanged.
```

**PASS**

## 7 · remove an edge, then undo: cart → product

_預期：the confirmation lists the edge's evidence (ProductService.java); one edge fewer after yes; as before after undo_

**user:** remove the edge from cart to product

`graph query plan (llm, router subgraph 0.53 (next path 0.49) unsure edit-like 1.00): [remove-edge(cart, product)]`

**bot:**
```
OK — removing the edge `cart` → `product` from the graph (reply "reverse" if that is backwards).
Please confirm the removal:
• `cart` → `product` · sync-http · confidence documented · from code
• references: code: cart/src/main/java/com/yas/cart/service/ProductService.java:26
• Afterwards, the next analysis of this repository drops the edge again if it finds it (a human edit, by probe); "undo" puts it back.
Reply "yes" to remove it, "cancel" to drop it, "reverse" to flip the direction.
```
**user:** yes

`(no plan: the edit dialogue took the message)`

**bot:**
```
✅ Removed: `cart` → `product`.
This report's graph is updated, and the next analysis of this repository drops the edge again if it finds it (kept with the repository's human edits). Reply "undo" to put it back.
```
**user:** undo

`(no plan: the edit dialogue took the message)`

**bot:**
```
↩️ Undone: removed `cart` → `product`. The graph is back to before this edit, and the repository's remembered edits no longer carry it.
```

**PASS**

## 8 · add an edge, then undo: kafka-connect → postgres

_預期：one edge more after it is written; as before after undo_

**user:** The graph is missing the edge from kafka-connect to postgres, please add it

`graph query plan (llm, router subgraph 0.56 (next path 0.47) unsure edit-like 0.87): [add-edge(kafka-connect, postgres)]`

**bot:**
```
OK — adding an edge `kafka-connect` → `postgres` (the first calls or connects to the second; reply "reverse" if that is backwards).
I searched the repository for `kafka-connect` → `postgres` and found 3 possible trace(s) the analysis did not draw:
1) `kafka/connects/debezium-order.json:6` "database.hostname": "postgres",
   a host/address key whose value is `postgres` · the tool attributes this file to `kafka` · the static layer read this file but drew no such edge
2) `kafka/connects/debezium-product.json:6` "database.hostname": "postgres",
   a host/address key whose value is `postgres` · the tool attributes this file to `kafka` · the static layer read this file but drew no such edge
3) `.env:41` POSTGRES_HOST=postgres
   a host/address key whose value is `postgres` · the static layer read this file but drew no such edge
Reply with the number(s) to use (e.g. 1,2); or paste your own reference (`file:line`, a link or a sentence); or "none".
```
**user:** 1

`(no plan: the edit dialogue took the message)`

**bot:**
```
What kind of edge is it?
1) sync-http (an HTTP/REST call)
2) grpc (a gRPC call)
3) async (through a message broker)
4) db (a database connection)
5) external (a host outside the cluster)
6) startup (start-up order only, not a call)
Suggested from the evidence you chose: db. Reply "ok" to take it, or a number.
```
**user:** ok

`(no plan: the edit dialogue took the message)`

**bot:**
```
Please confirm the change:
• `kafka-connect` → `postgres` · db · confidence documented (repository reference)
• references: kafka/connects/debezium-order.json:6
• marked as a human edit (provenance: human, by probe)
Reply "yes" to write it, "cancel" to drop it, "reverse" to flip the direction.
```
**user:** yes

`(no plan: the edit dialogue took the message)`

**bot:**
```
✅ Added: `kafka-connect` → `postgres` (db, documented)
This report's graph is updated, and the next analysis of this repository applies it again (kept with the repository's human edits). If a runtime run later observes the call, the edge turns solid like any other.
```
**user:** undo

`(no plan: the edit dialogue took the message)`

**bot:**
```
↩️ Undone: `kafka-connect` → `postgres` (db, documented). The graph is back to before this edit, and the repository's remembered edits no longer carry it.
```

**PASS**

