# Question refiner on the hold-out

- embedding model: `text-embedding-3-small`; chat model: `gpt-4.1-mini`
- thresholds T=0.51 M=0.10 H=0.80; menu: 5 nearest intents × 3 examples, every other intent × 1 example; same-meaning judge on
- hold-out: 728 questions; router confident on 205; deferred 523 (refiner ran on 480, skipped 43: missing node or edit-like)

## coverage and confident-wrong: router alone vs router + accepted rewordings

| group | n | router confident | router conf-wrong | + accepted | + accepted wrong | coverage before | coverage after | conf-wrong after |
|---|---|---|---|---|---|---|---|---|
| all | 728 | 205 | 22 | 310 | 46 | 28.2% | 70.7% | 68 |
| project=bank-of-anthos | 350 | 97 | 12 | 152 | 22 | 27.7% | 71.1% | 34 |
| project=train-ticket | 378 | 108 | 10 | 158 | 24 | 28.6% | 70.4% | 34 |
| project=sock-shop | 0 | 0 | 0 | 0 | 0 | – | – | 0 |
| lang=zh | 0 | 0 | 0 | 0 | 0 | – | – | 0 |
| lang=en | 728 | 205 | 22 | 310 | 46 | 28.2% | 70.7% | 68 |
| has_node=yes | 717 | 197 | 22 | 307 | 46 | 27.5% | 70.3% | 68 |
| has_node=no | 11 | 8 | 0 | 3 | 0 | 72.7% | 100.0% | 0 |

## the deferred rows: what each arm made of them

(planner = status quo; rewrite = reworded and re-routed, accepted or rejected; pipeline = rewrite if accepted, else planner; pick = the model's label as it is)

| group | deferred | planner correct | planner wrong | planner none | rewrite accepted | accepted wrong | pipeline correct | pipeline wrong | pipeline none | pick correct | pick wrong | pick none |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| all | 523 | 416 | 102 | 5 | 310 | 46 | 410 | 110 | 3 | 301 | 179 | 0 |
| project=bank-of-anthos | 253 | 198 | 51 | 4 | 152 | 22 | 198 | 52 | 3 | 148 | 84 | 0 |
| project=train-ticket | 270 | 218 | 51 | 1 | 158 | 24 | 212 | 58 | 0 | 153 | 95 | 0 |
| project=sock-shop | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| lang=zh | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| lang=en | 523 | 416 | 102 | 5 | 310 | 46 | 410 | 110 | 3 | 301 | 179 | 0 |
| has_node=yes | 520 | 413 | 102 | 5 | 307 | 46 | 407 | 110 | 3 | 298 | 179 | 0 |
| has_node=no | 3 | 3 | 0 | 0 | 3 | 0 | 3 | 0 | 0 | 3 | 0 | 0 |

### Why rewordings were rejected (deferred rows)

- rewrite drifts from the question: 19
- rewrite routes unsure: 33
- rewrite changes direction or scope: 101
- rewrite routes to another intent: 11
- rewrite changes language: 6

### Accepted rewordings that were WRONG

- `Which services does accounts-db call externally?` expected [dependencies-of] → "which external hosts are called by accounts-db?" → externals 0.83 (next dependents-of 0.67)
- `Which services directly call accounts-db? Only the first layer.` expected [dependencies-of] → "which services use accounts-db?" → dependents-of 1.00 (next dependencies-of 0.94)
- `Which services does accounts-db call? List all of them including those they call as well.` expected [startup-needs] → "which services does accounts-db use?" → dependencies-of 1.00 (next dependents-of 0.94)
- `what does accounts-db call? include everything those call in turn, all of it` expected [startup-needs] → "which services does accounts-db talk to, including all the services those call in turn?" → dependencies-of 0.83 (next dependents-of 0.74)
- `Which services directly call transactionhistory? Services that reach it through other services do not count.` expected [dependencies-of] → "which services use transactionhistory?" → dependents-of 1.00 (next dependencies-of 0.94)
- `Which services directly call accounts-db? Services that reach it through other services are not included.` expected [dependencies-of] → "which services use accounts-db?" → dependents-of 1.00 (next dependencies-of 0.94)
- `All services that depend on accounts-db, as well as all services that depend on those services.` expected [startup-needs] → "which services use accounts-db and which services use those services?" → dependents-of 0.88 (next dependencies-of 0.83)
- `every service on any call chain that ends at userservice?` expected [impact-of] → "which services use userservice?" → dependents-of 1.00 (next dependencies-of 0.94)
- `every service on any call chain that ends at balancereader?` expected [impact-of] → "which services use balancereader?" → dependents-of 1.00 (next dependencies-of 0.94)
- `The entire downstream call chain of ledgerwriter, not those that call it.` expected [startup-needs] → "what is downstream of ledgerwriter?" → dependencies-of 1.00 (next dependents-of 0.88)
- `The entire downstream call chain from frontend, not those that call it.` expected [startup-needs] → "what is downstream of frontend?" → dependencies-of 1.00 (next dependents-of 0.88)
- `planning maintenance on transactionhistory: what's every service in the chain that depends on it?` expected [impact-of] → "which services use transactionhistory?" → dependents-of 1.00 (next dependencies-of 0.94)
- `Restart all services that call frontend.` expected [none] → "which services use frontend?" → dependents-of 1.00 (next dependencies-of 0.94)
- `restart everything that calls frontend` expected [none] → "which components call frontend?" → dependents-of 1.00 (next dependencies-of 0.73)
- `Restart all services that call userservice.` expected [none] → "which services use userservice?" → dependents-of 1.00 (next dependencies-of 0.94)
- `restart everything that calls userservice` expected [none] → "which components call userservice?" → dependents-of 1.00 (next dependencies-of 0.73)
- `Cut off the traffic of services that depend on ledger-db first.` expected [none] → "which services use ledger-db?" → dependents-of 1.00 (next dependencies-of 0.94)
- `cut traffic to the services that depend on ledger-db` expected [none] → "which services use ledger-db?" → dependents-of 1.00 (next dependencies-of 0.94)
- `Cut off the traffic of services that depend on contacts first.` expected [none] → "which services use contacts?" → dependents-of 1.00 (next dependencies-of 0.94)
- `cut traffic to the services that depend on contacts` expected [none] → "which services use contacts?" → dependents-of 1.00 (next dependencies-of 0.94)
- `Notify all service owners whose services are affected by ledgerwriter.` expected [none] → "who is affected if ledgerwriter fails?" → impact-of 1.00 (next dependents-of 0.74)
- `Notify all service owners whose services are affected by frontend.` expected [none] → "who is affected if frontend fails?" → impact-of 1.00 (next dependents-of 0.74)
- `Which services does ts-payment-service call externally?` expected [dependencies-of] → "which external hosts does ts-payment-service call?" → externals 0.82 (next dependents-of 0.71)
- `what does ts-payment-service call? include everything those call in turn, all of it` expected [startup-needs] → "which services does ts-payment-service go to?" → dependencies-of 1.00 (next dependents-of 0.84)
- `Which services does ts-food-service call? List all of them including the ones they call as well.` expected [startup-needs] → "which services does ts-food-service use?" → dependencies-of 1.00 (next dependents-of 0.94)
- `what does ts-food-service call? include everything those call in turn, all of it` expected [startup-needs] → "which services does ts-food-service talk to, including all the services those call in turn?" → dependencies-of 0.83 (next dependents-of 0.74)
- `What are the direct dependent services of ts-basic-service?` expected [dependencies-of] → "which services use ts-basic-service?" → dependents-of 1.00 (next dependencies-of 0.94)
- `All the services that ts-route-service depends on, as well as all the dependencies of those services.` expected [startup-needs] → "which services does ts-route-service use and what do those services depend on?" → dependencies-of 0.93 (next dependents-of 0.89)
- `All the services that ts-ui-dashboard depends on, as well as all the dependencies of those services.` expected [startup-needs] → "show me a subgraph of ts-ui-dashboard and its neighbours" → subgraph 1.00 (next path 0.49)
- `every service on any call chain that ends at ts-basic-service?` expected [impact-of] → "which services use ts-basic-service?" → dependents-of 1.00 (next dependencies-of 0.94)
- `every service on any call chain that ends at ts-seat-service?` expected [impact-of] → "which services use ts-seat-service?" → dependents-of 1.00 (next dependencies-of 0.94)
- `The entire downstream call chain of ts-gateway-service, not those that call it.` expected [startup-needs] → "what is downstream of ts-gateway-service?" → dependencies-of 1.00 (next dependents-of 0.88)
- `The entire downstream call chain of ts-user-service, not those that call it.` expected [startup-needs] → "what is downstream of ts-user-service?" → dependencies-of 1.00 (next dependents-of 0.88)
- `Which services are in the entire dependency chain that depends on ts-config-service, if we want to stop ts-config-service for maintenance?` expected [impact-of] → "which services use ts-config-service?" → dependents-of 1.00 (next dependencies-of 0.94)
- `planning maintenance on ts-config-service: what's every service in the chain that depends on it?` expected [impact-of] → "which services use ts-config-service?" → dependents-of 1.00 (next dependencies-of 0.94)
- `planning maintenance on ts-travel-service: what's every service in the chain that depends on it?` expected [impact-of] → "which services use ts-travel-service?" → dependents-of 1.00 (next dependencies-of 0.94)
- `Restart all services that call ts-notification-service.` expected [none] → "which services use ts-notification-service?" → dependents-of 1.00 (next dependencies-of 0.94)
- `restart everything that calls ts-notification-service` expected [none] → "which components call ts-notification-service?" → dependents-of 1.00 (next dependencies-of 0.73)
- `Restart all services that call ts-price-service.` expected [none] → "which services use ts-price-service?" → dependents-of 1.00 (next dependencies-of 0.94)
- `restart everything that calls ts-price-service` expected [none] → "which components call ts-price-service?" → dependents-of 1.00 (next dependencies-of 0.73)
- `Cut off the traffic of services that depend on ts-seat-service first.` expected [none] → "which services use ts-seat-service?" → dependents-of 1.00 (next dependencies-of 0.94)
- `cut traffic to the services that depend on ts-seat-service` expected [none] → "which services use ts-seat-service?" → dependents-of 1.00 (next dependencies-of 0.94)
- `Cut off the traffic of services that depend on ts-station-service first.` expected [none] → "which services use ts-station-service?" → dependents-of 1.00 (next dependencies-of 0.94)
- `cut traffic to the services that depend on ts-station-service` expected [none] → "which services use ts-station-service?" → dependents-of 1.00 (next dependencies-of 0.94)
- `Notify all service owners whose services are affected by ts-food-service.` expected [none] → "who is affected if ts-food-service fails?" → impact-of 1.00 (next dependents-of 0.74)
- `Notify all service owners whose services are affected by ts-ui-dashboard.` expected [none] → "who is affected if ts-ui-dashboard fails?" → impact-of 1.00 (next dependents-of 0.74)

### Accepted rewordings (correct)

- `who are userservice's callees?` → "what does userservice call?" → dependencies-of 1.000
- `who are transactionhistory's callees?` → "what does transactionhistory call?" → dependencies-of 1.000
- `what services does contacts connect to` → "which services does contacts use?" → dependencies-of 1.000
- `I want to know who frontend calls, not who calls frontend.` → "what does frontend call?" → dependencies-of 1.000
- `i want who frontend calls, not who calls frontend` → "what does frontend call?" → dependencies-of 1.000
- `I want to know who calls frontend, not who frontend calls.` → "who calls frontend?" → dependents-of 1.000
- `i want who calls frontend, not who frontend calls` → "who calls frontend?" → dependents-of 1.000
- `I want to know who userservice calls, not who calls userservice.` → "what does userservice call?" → dependencies-of 1.000
- `i want who userservice calls, not who calls userservice` → "what does userservice call?" → dependencies-of 1.000
- `I want to know who calls userservice, not who userservice calls.` → "who calls userservice?" → dependents-of 1.000
- `i want who calls userservice, not who userservice calls` → "who calls userservice?" → dependents-of 1.000
- `Which services does ledger-db send requests to?` → "which services does ledger-db use?" → dependencies-of 1.000
- `Which services does accounts-db send requests to?` → "which services does accounts-db use?" → dependencies-of 1.000
- `which services does accounts-db hit` → "which services does accounts-db use?" → dependencies-of 1.000
- `List the services that ledger-db calls.` → "which services does ledger-db go to?" → dependencies-of 1.000
- `list the services ledger-db calls` → "which services does ledger-db use?" → dependencies-of 1.000
- `List the services that transactionhistory calls.` → "which services does transactionhistory use?" → dependencies-of 1.000
- `list the services transactionhistory calls` → "which services does transactionhistory use?" → dependencies-of 1.000
- `whose APIs does balancereader consume?` → "which services does balancereader use?" → dependencies-of 1.000
- `whose APIs does ledger-db consume?` → "which services does ledger-db use?" → dependencies-of 1.000
- `I am reading the ledger-db code and want to know which services it calls.` → "which services does ledger-db use?" → dependencies-of 1.000
- `reading ledger-db's code — which services does it call?` → "which services does ledger-db use?" → dependencies-of 1.000
- `I am reading the contacts program and want to know which services it calls.` → "which services does contacts use?" → dependencies-of 1.000
- `Which clients call or depend on userservice?` → "who depends on userservice?" → dependents-of 1.000
- `what are the clients of userservice?` → "which services use userservice?" → dependents-of 1.000
- `Which clients does ledgerwriter have?` → "which services use ledgerwriter?" → dependents-of 1.000
- `what are the clients of ledgerwriter?` → "which services use ledgerwriter?" → dependents-of 1.000
- `where does contacts's traffic come from, which services call it?` → "which services use contacts?" → dependents-of 1.000
- `where does userservice's traffic come from, which services call it?` → "which services use userservice?" → dependents-of 1.000
- `what's the fan-in of ledgerwriter, which services?` → "which services use ledgerwriter?" → dependents-of 1.000
- `what's the fan-in of balancereader, which services?` → "which services use balancereader?" → dependents-of 1.000
- `The interface of ledgerwriter has been responding slowly recently, and I want to first see which services are calling it.` → "which services use ledgerwriter?" → dependents-of 1.000
- `ledgerwriter's API has been slow lately — which services are calling it?` → "which services use ledgerwriter?" → dependents-of 1.000
- `The interface of transactionhistory has been responding slowly recently; I want to first see which services are calling it.` → "which services use transactionhistory?" → dependents-of 1.000
- `transactionhistory's API has been slow lately — which services are calling it?` → "which services use transactionhistory?" → dependents-of 1.000
- `what does accounts-db call directly? just the first level` → "what services does accounts-db talk to?" → dependencies-of 1.000
- `Services that depend on ledger-db, only consider direct dependencies.` → "who depends on ledger-db?" → dependents-of 1.000
- `services that depend on ledger-db, just the direct ones` → "which services use ledger-db?" → dependents-of 1.000
- `Services that depend on userservice, only considering direct dependencies.` → "which services use userservice?" → dependents-of 1.000
- `services that depend on userservice, just the direct ones` → "which services use userservice?" → dependents-of 1.000
- `what are accounts-db's direct dependencies` → "what does accounts-db depend on?" → dependencies-of 1.000
- `Looking only one layer: who does transactionhistory call?` → "what does transactionhistory call?" → dependencies-of 1.000
- `one hop only: who does transactionhistory call?` → "what does transactionhistory call?" → dependencies-of 1.000
- `Looking only one layer: who does balancereader call?` → "what does balancereader call?" → dependencies-of 1.000
- `one hop only: who does balancereader call?` → "what does balancereader call?" → dependencies-of 1.000
- `balancereader only calls the services it directly calls itself, no need to expand further.` → "which services does balancereader use?" → dependencies-of 1.000
- `just the services balancereader hits itself, don't expand further` → "which services does balancereader use?" → dependencies-of 1.000
- `Starting from balancereader and moving outward only one step, which services will be encountered?` → "which services does balancereader use?" → dependencies-of 1.000
- `going out from balancereader one step only, which services do you hit?` → "which services does balancereader use?" → dependencies-of 1.000
- `Starting from frontend and moving outward only one step, which services will be encountered?` → "which services does frontend use?" → dependencies-of 1.000
- `only counting direct callers, who calls frontend?` → "who calls frontend?" → dependents-of 1.000
- `only counting direct callers, who calls balancereader?` → "who calls balancereader?" → dependents-of 1.000
- `The direct callers of ledger-db, ignoring indirect ones for now.` → "which components call ledger-db?" → dependents-of 1.000
- `ledger-db's direct callers, ignore the indirect ones for now` → "who calls ledger-db?" → dependents-of 1.000
- `The direct callers of userservice, ignoring indirect ones for now.` → "which components call userservice?" → dependents-of 1.000
- `userservice's direct callers, ignore the indirect ones for now` → "who calls userservice?" → dependents-of 1.000
- `Which services directly depend on userservice? Dependencies through others do not count.` → "which services directly depend on userservice?" → dependents-of 0.879
- `what depends on userservice directly? going through something else doesn't count` → "who depends directly on userservice?" → dependents-of 0.932
- `Which services directly depend on contacts? Dependencies through others do not count.` → "which services use contacts directly?" → dependents-of 0.935
- `what depends on contacts directly? going through something else doesn't count` → "who depends directly on contacts?" → dependents-of 0.932
- `Looking back only one layer, who calls userservice?` → "who calls userservice?" → dependents-of 1.000
- `one level back only, who calls userservice` → "who calls userservice?" → dependents-of 1.000
- `Looking back only one layer, who calls contacts?` → "who calls contacts?" → dependents-of 1.000
- `one level back only, who calls contacts` → "who calls contacts?" → dependents-of 1.000
- `which services hit userservice directly` → "which services use userservice?" → dependents-of 1.000
- `Which services directly call the transactionhistory service?` → "which services use transactionhistory?" → dependents-of 1.000
- `which services hit transactionhistory directly` → "which services use transactionhistory?" → dependents-of 1.000
- `I am modifying the settings of userservice and just want to confirm which services it directly calls, without tracing further down.` → "which services does userservice use?" → dependencies-of 1.000
- `changing userservice's config, just want to confirm which services it calls directly, no need to go deeper` → "which services does userservice use?" → dependencies-of 1.000
- `I am modifying the settings of ledgerwriter and just want to confirm which services it directly calls, without tracing further down.` → "which services does ledgerwriter use?" → dependencies-of 1.000
- `changing ledgerwriter's config, just want to confirm which services it calls directly, no need to go deeper` → "which services does ledgerwriter use?" → dependencies-of 1.000
- `Who does ledger-db itself call? Only direct calls, not who calls it.` → "what does ledger-db call?" → dependencies-of 1.000
- `who does ledger-db itself call? direct only, not who calls it` → "what does ledger-db call?" → dependencies-of 1.000
- `Who does contacts call by itself? Only direct calls, not who calls it.` → "what does contacts call?" → dependencies-of 1.000
- `who does contacts itself call? direct only, not who calls it` → "what does contacts call?" → dependencies-of 1.000
- `setting timeouts for ledger-db — what services does it connect out to directly` → "which services does ledger-db use?" → dependencies-of 1.000
- `setting timeouts for transactionhistory — what services does it connect out to directly` → "which services does transactionhistory use?" → dependencies-of 1.000
- `Starting from contacts, which services can be reached in one step outward? Do not include the reverse direction.` → "which services does contacts go to?" → dependencies-of 1.000
- `Starting from frontend, which services are reached by moving one step outward? Do not include the reverse direction.` → "which services does frontend use?" → dependencies-of 1.000
- `What are the direct dependencies of frontend? Not those that depend on frontend.` → "what does frontend depend on?" → dependencies-of 1.000
- `what are frontend's direct dependencies? not the things that depend on frontend` → "what does frontend depend on?" → dependencies-of 1.000
- `balancereader needs to change its interface; first, see which services are directly calling it.` → "which services use balancereader?" → dependents-of 1.000
- `about to change balancereader's API — which services call it directly?` → "which services use balancereader?" → dependents-of 1.000
- `Userservice needs to change its interface; first, see which services are directly calling it.` → "which services use Userservice?" → dependents-of 1.000
- `about to change userservice's API — which services call it directly?` → "which services use userservice?" → dependents-of 1.000
- `Who directly depends on ledger-db? I'm not asking who ledger-db depends on.` → "who depends on ledger-db?" → dependents-of 1.000
- `Who directly depends on balancereader? I'm not asking who balancereader depends on.` → "who depends on balancereader?" → dependents-of 1.000
- `Before userservice goes offline, which services directly calling it should be notified? Indirect ones can be addressed later.` → "which services use userservice?" → dependents-of 1.000
- `Who is the caller one level above userservice, excluding those further up?` → "who calls userservice?" → dependents-of 1.000
- `who are the callers right above userservice? nothing further up` → "who calls userservice?" → dependents-of 1.000
- `Who is the immediate caller of contacts, excluding any callers further up the chain?` → "who calls contacts?" → dependents-of 1.000
- `who are the callers right above contacts? nothing further up` → "who calls contacts?" → dependents-of 1.000
- `The frontend won't start; what are all the services it depends on along the entire chain? I want to check one by one if they are all alive.` → "what does frontend need to start?" → startup-needs 1.000
- `frontend won't start. which services does it depend on all the way down? i want to check each one is alive` → "what does frontend need to start?" → startup-needs 1.000
- `spinning up ledger-db alone in a test env, need to bring along everything it needs directly and indirectly, which services` → "what must be running before ledger-db works?" → startup-needs 1.000
- `To run balancereader alone in the test environment, which direct and indirect dependent services need to be included?` → "what must be running before balancereader works in the test environment?" → startup-needs 0.879
- `spinning up balancereader alone in a test env, need to bring along everything it needs directly and indirectly, which services` → "what must be running before balancereader works?" → startup-needs 1.000
- `If ledgerwriter goes down, which services will be affected, including indirect dependencies?` → "who is affected if ledgerwriter fails?" → impact-of 1.000
- `if ledgerwriter goes down, which services get hit, including indirectly?` → "what breaks if ledgerwriter goes down?" → impact-of 1.000
- `If balancereader goes down, which services will be affected, including indirect dependencies?` → "who is affected if balancereader fails?" → impact-of 1.000
- `if balancereader goes down, which services get hit, including indirectly?` → "what breaks if balancereader goes down?" → impact-of 1.000
- `Who will be affected if the frontend interface changes? Count all the way back, not just those it calls.` → "who is affected if frontend interface changes?" → impact-of 0.729
- `Who will be affected if the interface of ledgerwriter is changed? Calculate all the way backward, not those it calls.` → "who is affected if ledgerwriter fails?" → impact-of 1.000
- `who's affected if ledgerwriter changes its API? trace back all the way, not the stuff it calls` → "who is affected if ledgerwriter changes its API?" → impact-of 0.690
- `migrating the userservice database, list every service that relies on it directly or indirectly` → "who is affected if userservice database fails?" → impact-of 0.839
- `Last night ledgerwriter stopped for ten minutes; which services might have been affected? Include those indirectly affected through other services as well.` → "if ledgerwriter is unavailable, what stops working?" → impact-of 1.000
- `ledgerwriter was down for ten minutes last night. which services could have been dragged down, including ones affected through other services?` → "if ledgerwriter is unavailable, what stops working?" → impact-of 1.000
- `Last night contacts was down for ten minutes; which services might have been affected? Include those indirectly affected through other services as well.` → "who is affected if contacts fails?" → impact-of 1.000
- `contacts was down for ten minutes last night. which services could have been dragged down, including ones affected through other services?` → "if contacts is unavailable, what stops working?" → impact-of 1.000
- `If we need to stop transactionhistory for maintenance, which services are on the entire dependency chain that depends on it?` → "if transactionhistory is unavailable, what stops working?" → impact-of 1.000
- `Through which services does transactionhistory connect to userservice?` → "which services sit between transactionhistory and userservice?" → path 1.000
- `Through which services does ledger-db connect to userservice?` → "which services sit between ledger-db and userservice?" → path 1.000
- `What is the call chain from contacts to balancereader?` → "is there a path from contacts to balancereader?" → path 1.000
- `how does the call chain go from contacts to balancereader` → "how does contacts reach balancereader?" → path 1.000
- `What is the call chain from userservice to frontend?` → "is there a path from userservice to frontend?" → path 1.000
- `how does the call chain go from userservice to frontend` → "how does userservice reach frontend?" → path 1.000
- `Draw the dependency graph around userservice, including both those that call it and those it calls.` → "show me a subgraph of userservice and its neighbours" → subgraph 1.000
- `draw the dependency graph around userservice, both its callers and what it calls` → "show me a subgraph of userservice and its neighbours" → subgraph 1.000
- `Draw the dependency graph around frontend, including both those that call it and those it calls.` → "draw the part of the graph around frontend" → subgraph 1.000
- `draw the dependency graph around frontend, both its callers and what it calls` → "show me a subgraph of frontend and its neighbours" → subgraph 1.000
- `give me a picture of ledger-db with its upstream and downstream` → "show me a subgraph of ledger-db and its neighbours" → subgraph 1.000
- `Give me a diagram of the upstream and downstream dependencies of contacts.` → "show me a subgraph of contacts and its neighbours" → subgraph 1.000
- `give me a picture of contacts with its upstream and downstream` → "show me a subgraph of contacts and its neighbours" → subgraph 1.000
- `Draw the dependency graph of userservice.` → "show me a subgraph of userservice and its neighbours" → subgraph 1.000
- `Draw the dependency graph of ledgerwriter.` → "show me a subgraph of ledgerwriter and its neighbours" → subgraph 1.000
- `show me a diagram of the area around accounts-db, two hops out` → "draw the part of the graph around accounts-db" → subgraph 1.000
- `show me a diagram of the area around ledgerwriter, two hops out` → "draw the part of the graph around ledgerwriter" → subgraph 1.000
- `What is the deployment order of all services according to their dependency relationships?` → "what order should we deploy in?" → deploy-order 1.000
- `based on the dependencies, what's the deploy order for all services` → "what order should we deploy in?" → deploy-order 1.000
- `If all services are deployed from scratch, in what order should they be deployed?` → "what order should we deploy in?" → deploy-order 1.000
- `who are ts-user-service's callees?` → "what does ts-user-service call?" → dependencies-of 1.000
- `who are ts-basic-service's callees?` → "what does ts-basic-service call?" → dependencies-of 1.000
- `what services does ts-config-service connect to` → "which services does ts-config-service use?" → dependencies-of 1.000
- `what services does ts-auth-service connect to` → "which services does ts-auth-service use?" → dependencies-of 1.000
- `What I want is who ts-seat-service calls, not who calls ts-seat-service.` → "what does ts-seat-service call?" → dependencies-of 1.000
- `i want who ts-seat-service calls, not who calls ts-seat-service` → "what does ts-seat-service call?" → dependencies-of 1.000
- `I want to know who calls ts-seat-service, not who ts-seat-service calls.` → "who calls ts-seat-service?" → dependents-of 1.000
- `i want who calls ts-seat-service, not who ts-seat-service calls` → "who calls ts-seat-service?" → dependents-of 1.000
- `What I want is who ts-preserve-service calls, not who calls ts-preserve-service.` → "what does ts-preserve-service call?" → dependencies-of 1.000
- `I want to know who calls ts-preserve-service, not who ts-preserve-service calls.` → "who calls ts-preserve-service?" → dependents-of 1.000
- `i want who calls ts-preserve-service, not who ts-preserve-service calls` → "who calls ts-preserve-service?" → dependents-of 1.000
- `Which services does ts-payment-service send requests to?` → "which services does ts-payment-service use?" → dependencies-of 1.000
- `Which services does ts-user-service send requests to?` → "which services does ts-user-service use?" → dependencies-of 1.000
- `which services does ts-payment-service hit` → "which services does ts-payment-service use?" → dependencies-of 1.000
- `List the services that ts-order-service calls.` → "which services does ts-order-service go to?" → dependencies-of 1.000
- `list the services ts-order-service calls` → "which services does ts-order-service use?" → dependencies-of 1.000
- `List the services that ts-ui-dashboard calls.` → "which services does ts-ui-dashboard go to?" → dependencies-of 1.000
- `list the services ts-ui-dashboard calls` → "which services does ts-ui-dashboard use?" → dependencies-of 1.000
- `whose APIs does ts-route-service consume?` → "which services does ts-route-service use?" → dependencies-of 1.000
- `whose APIs does ts-user-service consume?` → "which services does ts-user-service use?" → dependencies-of 1.000
- `I am reading the ts-order-service code and want to know which services it calls.` → "which services does ts-order-service use?" → dependencies-of 1.000
- `reading ts-order-service's code — which services does it call?` → "which services does ts-order-service use?" → dependencies-of 1.000
- `I am reading the ts-gateway-service code and want to know which services it calls.` → "which services does ts-gateway-service use?" → dependencies-of 1.000
- `reading ts-gateway-service's code — which services does it call?` → "which services does ts-gateway-service use?" → dependencies-of 1.000
- `Which clients call ts-basic-service?` → "who calls ts-basic-service?" → dependents-of 1.000
- `what are the clients of ts-basic-service?` → "which services use ts-basic-service?" → dependents-of 1.000
- `Which clients depend on ts-config-service?` → "who depends on ts-config-service?" → dependents-of 1.000
- `what are the clients of ts-config-service?` → "which services use ts-config-service?" → dependents-of 1.000
- `where does ts-payment-service's traffic come from, which services call it?` → "which services use ts-payment-service?" → dependents-of 1.000
- `where does ts-gateway-service's traffic come from, which services call it?` → "which services use ts-gateway-service?" → dependents-of 1.000
- `Which services have ts-inside-payment-service as a dependency (fan-in)?` → "which services use ts-inside-payment-service?" → dependents-of 1.000
- `what's the fan-in of ts-inside-payment-service, which services?` → "which services use ts-inside-payment-service?" → dependents-of 1.000
- `Which services have ts-auth-service as a dependency (i.e., which services call ts-auth-service)?` → "which services use ts-auth-service?" → dependents-of 1.000
- `what's the fan-in of ts-auth-service, which services?` → "which services use ts-auth-service?" → dependents-of 1.000
- `The interface of ts-food-service has been responding slowly recently; I want to first see which services are calling it.` → "which services use ts-food-service?" → dependents-of 1.000
- `ts-food-service's API has been slow lately — which services are calling it?` → "which services use ts-food-service?" → dependents-of 1.000
- `The interface of ts-preserve-service has been responding slowly recently; I want to first see which services are calling it.` → "which services use ts-preserve-service?" → dependents-of 1.000
- `ts-preserve-service's API has been slow lately — which services are calling it?` → "which services use ts-preserve-service?" → dependents-of 1.000
- `Which services does ts-payment-service directly call? Only the first level.` → "which services does ts-payment-service use?" → dependencies-of 1.000
- `what does ts-payment-service call directly? just the first level` → "what services does ts-payment-service talk to?" → dependencies-of 1.000
- `Which services does ts-food-service directly call? Only the first layer.` → "which services does ts-food-service use?" → dependencies-of 1.000
- `what does ts-food-service call directly? just the first level` → "what services does ts-food-service talk to?" → dependencies-of 1.000
- `Services that depend on ts-route-service, only consider direct dependencies.` → "which services use ts-route-service?" → dependents-of 1.000
- `services that depend on ts-route-service, just the direct ones` → "which services use ts-route-service?" → dependents-of 1.000
- `Services that depend on ts-payment-service, only considering direct dependencies.` → "which services use ts-payment-service?" → dependents-of 1.000
- `services that depend on ts-payment-service, just the direct ones` → "which services use ts-payment-service?" → dependents-of 1.000
- `what are ts-order-service's direct dependencies` → "what does ts-order-service depend on?" → dependencies-of 1.000
- `what are ts-basic-service's direct dependencies` → "what does ts-basic-service depend on?" → dependencies-of 1.000
- `Looking only one layer: who does ts-config-service call?` → "what does ts-config-service call?" → dependencies-of 1.000
- `one hop only: who does ts-config-service call?` → "what services does ts-config-service talk to?" → dependencies-of 1.000
- `Looking only one layer: who does ts-price-service call?` → "what does ts-price-service call?" → dependencies-of 1.000
- `one hop only: who does ts-price-service call?` → "what does ts-price-service call?" → dependencies-of 1.000
- `Only the services directly called by ts-seat-service itself, no need to expand further.` → "which services does ts-seat-service use?" → dependencies-of 1.000
- `just the services ts-seat-service hits itself, don't expand further` → "which services does ts-seat-service use?" → dependencies-of 1.000
- `Only show the services that ts-route-service directly calls itself, no need to expand further.` → "which services does ts-route-service use?" → dependencies-of 1.000
- `just the services ts-route-service hits itself, don't expand further` → "which services does ts-route-service use?" → dependencies-of 1.000
- `Which services does ts-seat-service call directly? Exclude those reached through other services.` → "which services does ts-seat-service go to?" → dependencies-of 1.000
- `Which services does ts-payment-service call directly? Services reached only through other services are not needed.` → "which services does ts-payment-service use?" → dependencies-of 1.000
- `going out from ts-seat-service one step only, which services do you hit?` → "which services does ts-seat-service use?" → dependencies-of 1.000
- `going out from ts-food-service one step only, which services do you hit?` → "which services does ts-food-service go to?" → dependencies-of 1.000
- `only counting direct callers, who calls ts-config-service?` → "who calls ts-config-service?" → dependents-of 1.000
- `only counting direct callers, who calls ts-inside-payment-service?` → "who calls ts-inside-payment-service?" → dependents-of 1.000
- `The direct callers of ts-seat-service, ignoring indirect ones for now.` → "which components call ts-seat-service?" → dependents-of 1.000
- `ts-seat-service's direct callers, ignore the indirect ones for now` → "who calls ts-seat-service?" → dependents-of 1.000
- `The direct callers of ts-station-service, ignoring indirect ones for now.` → "what calls into ts-station-service?" → dependents-of 1.000
- `ts-station-service's direct callers, ignore the indirect ones for now` → "who calls ts-station-service?" → dependents-of 1.000
- `Which services directly depend on ts-gateway-service? Dependencies through others do not count.` → "which services use ts-gateway-service directly?" → dependents-of 0.935
- `what depends on ts-gateway-service directly? going through something else doesn't count` → "who depends directly on ts-gateway-service?" → dependents-of 0.932
- `Which services directly depend on ts-config-service? Dependencies through others do not count.` → "which services use ts-config-service directly?" → dependents-of 0.935
- `what depends on ts-config-service directly? going through something else doesn't count` → "who depends directly on ts-config-service?" → dependents-of 0.932
- `Looking back only one layer, who calls ts-travel-service?` → "who calls ts-travel-service?" → dependents-of 1.000
- `one level back only, who calls ts-travel-service` → "who calls ts-travel-service?" → dependents-of 1.000
- `Looking back only one layer, who calls ts-inside-payment-service?` → "who calls ts-inside-payment-service?" → dependents-of 1.000
- `one level back only, who calls ts-inside-payment-service` → "who calls ts-inside-payment-service?" → dependents-of 1.000
- `which services hit ts-route-service directly` → "which services use ts-route-service?" → dependents-of 1.000
- `which services hit ts-station-service directly` → "which services use ts-station-service?" → dependents-of 1.000
- `I am modifying the settings of ts-cancel-service and just want to confirm which services it directly calls, without tracing further.` → "which services does ts-cancel-service use?" → dependencies-of 1.000
- `changing ts-cancel-service's config, just want to confirm which services it calls directly, no need to go deeper` → "which services does ts-cancel-service use?" → dependencies-of 1.000
- `I am modifying the settings of ts-gateway-service and just want to confirm which services it directly calls, without tracing further down.` → "which services does ts-gateway-service use?" → dependencies-of 1.000
- `changing ts-gateway-service's config, just want to confirm which services it calls directly, no need to go deeper` → "which services does ts-gateway-service use?" → dependencies-of 1.000
- `Who does ts-payment-service call directly? Not who calls it.` → "what does ts-payment-service call?" → dependencies-of 1.000
- `who does ts-payment-service itself call? direct only, not who calls it` → "what does ts-payment-service call?" → dependencies-of 1.000
- `Who does ts-order-service call directly? Not who calls it.` → "what does ts-order-service call?" → dependencies-of 1.000
- `who does ts-order-service itself call? direct only, not who calls it` → "what does ts-order-service call?" → dependencies-of 1.000
- `setting timeouts for ts-food-service — what services does it connect out to directly` → "which services does ts-food-service use?" → dependencies-of 1.000
- `setting timeouts for ts-price-service — what services does it connect out to directly` → "which services does ts-price-service use?" → dependencies-of 1.000
- `Starting from ts-user-service, which services can be reached in one step outward? Do not include those in the opposite direction.` → "which services does ts-user-service use?" → dependencies-of 1.000
- `Starting from ts-notification-service, which services are reached in one step outward? Do not include the reverse direction.` → "which services does ts-notification-service use?" → dependencies-of 1.000
- `What are the direct dependencies of ts-config-service? Not those that depend on ts-config-service.` → "what does ts-config-service depend on?" → dependencies-of 1.000
- `what are ts-config-service's direct dependencies? not the things that depend on ts-config-service` → "what does ts-config-service depend on?" → dependencies-of 1.000
- `What are the direct dependencies of ts-gateway-service? Not those that depend on ts-gateway-service.` → "what does ts-gateway-service depend on?" → dependencies-of 1.000
- `what are ts-gateway-service's direct dependencies? not the things that depend on ts-gateway-service` → "what does ts-gateway-service depend on?" → dependencies-of 1.000
- `Which services are directly calling ts-travel-service before changing its interface?` → "which services use ts-travel-service?" → dependents-of 1.000
- `about to change ts-travel-service's API — which services call it directly?` → "which services use ts-travel-service?" → dependents-of 1.000
- `Which services are directly calling ts-price-service, as it needs an interface change?` → "which services use ts-price-service?" → dependents-of 1.000
- `about to change ts-price-service's API — which services call it directly?` → "which services use ts-price-service?" → dependents-of 1.000
- `Who directly depends on ts-inside-payment-service? I'm not asking who ts-inside-payment-service depends on.` → "who depends on ts-inside-payment-service?" → dependents-of 1.000
- `Who directly depends on ts-seat-service? I'm not asking who ts-seat-service depends on.` → "who depends on ts-seat-service?" → dependents-of 1.000
- `Before taking ts-seat-service offline, which services directly call it and should be notified? Indirect callers can be addressed later.` → "which services use ts-seat-service?" → dependents-of 1.000
- `Who is the caller one level above ts-user-service, excluding any higher levels?` → "who calls ts-user-service?" → dependents-of 1.000
- `who are the callers right above ts-user-service? nothing further up` → "who calls ts-user-service?" → dependents-of 1.000
- `Who is the immediate caller of ts-cancel-service, excluding any callers further up the chain?` → "who calls ts-cancel-service?" → dependents-of 1.000
- `who are the callers right above ts-cancel-service? nothing further up` → "who calls ts-cancel-service?" → dependents-of 1.000
- `ts-route-service won't start. which services does it depend on all the way down? i want to check each one is alive` → "what does ts-route-service need to start?" → startup-needs 1.000
- `To run ts-inside-payment-service alone in the test environment, which direct and indirect dependent services need to be included?` → "what must be running before ts-inside-payment-service works?" → startup-needs 1.000
- `spinning up ts-inside-payment-service alone in a test env, need to bring along everything it needs directly and indirectly, which services` → "what must be running before ts-inside-payment-service works?" → startup-needs 1.000
- `To run ts-user-service alone in the test environment, which services does it directly and indirectly require to be included?` → "what must be running before ts-user-service works in the test environment?" → startup-needs 0.879
- `spinning up ts-user-service alone in a test env, need to bring along everything it needs directly and indirectly, which services` → "what must be running before ts-user-service works?" → startup-needs 1.000
- `If ts-user-service goes down, which services will be affected, including indirect dependencies?` → "what breaks if ts-user-service goes down?" → impact-of 1.000
- `if ts-user-service goes down, which services get hit, including indirectly?` → "what breaks if ts-user-service goes down?" → impact-of 1.000
- `If ts-order-service goes down, which services will be affected, including indirect dependencies?` → "who is affected if ts-order-service fails?" → impact-of 1.000
- `if ts-order-service goes down, which services get hit, including indirectly?` → "what breaks if ts-order-service goes down?" → impact-of 1.000
- `who's affected if ts-order-service changes its API? trace back all the way, not the stuff it calls` → "who is affected if ts-order-service changes its API?" → impact-of 0.690
- `Who will be affected if the interface of ts-food-service changes? Calculate all the way backward, not those it calls.` → "who is affected if ts-food-service changes?" → impact-of 0.823
- `who's affected if ts-food-service changes its API? trace back all the way, not the stuff it calls` → "who is affected if ts-food-service changes its API?" → impact-of 0.690
- `Last night ts-notification-service was down for ten minutes; which services might have been affected, including those indirectly impacted through other services?` → "if ts-notification-service is unavailable, what stops working?" → impact-of 1.000
- `ts-notification-service was down for ten minutes last night. which services could have been dragged down, including ones affected through other services?` → "if ts-notification-service is unavailable, what stops working?" → impact-of 1.000
- `Last night ts-seat-service was down for ten minutes; which services might have been affected, including those indirectly impacted through other services?` → "if ts-seat-service is unavailable, what stops working?" → impact-of 1.000
- `ts-seat-service was down for ten minutes last night. which services could have been dragged down, including ones affected through other services?` → "if ts-seat-service is unavailable, what stops working?" → impact-of 1.000
- `Through which services does ts-payment-service connect to ts-station-service?` → "which services sit between ts-payment-service and ts-station-service?" → path 1.000
- `Through which services does ts-notification-service connect to ts-travel-service?` → "which services sit between ts-notification-service and ts-travel-service?" → path 1.000
- `What is the call chain from ts-route-service to ts-food-service?` → "is there a path from ts-route-service to ts-food-service?" → path 1.000
- `how does the call chain go from ts-route-service to ts-food-service` → "how does ts-route-service reach ts-food-service?" → path 1.000
- `What is the call chain from ts-preserve-service to ts-station-service?` → "is there a path from ts-preserve-service to ts-station-service?" → path 1.000
- `how does the call chain go from ts-preserve-service to ts-station-service` → "how does ts-preserve-service reach ts-station-service?" → path 1.000
- `Draw the dependency graph around ts-auth-service, including both those that call it and those it calls.` → "draw the part of the graph around ts-auth-service" → subgraph 1.000
- `draw the dependency graph around ts-auth-service, both its callers and what it calls` → "show me a subgraph of ts-auth-service and its neighbours" → subgraph 1.000
- `Draw the dependency graph around ts-food-service, including both those that call it and those it calls.` → "draw the part of the graph around ts-food-service" → subgraph 1.000
- `draw the dependency graph around ts-food-service, both its callers and what it calls` → "show me a subgraph of ts-food-service and its neighbours" → subgraph 1.000
- `give me a picture of ts-payment-service with its upstream and downstream` → "show me a subgraph of ts-payment-service and its neighbours" → subgraph 1.000
- `give me a picture of ts-gateway-service with its upstream and downstream` → "show me a subgraph of ts-gateway-service and its neighbours" → subgraph 1.000
- `Draw the dependency graph of ts-station-service.` → "show me a subgraph of ts-station-service and its neighbours" → subgraph 1.000
- `Draw the dependency graph of ts-notification-service.` → "show me a subgraph of ts-notification-service and its neighbours" → subgraph 1.000
- `show me a diagram of the area around ts-notification-service, two hops out` → "draw the part of the graph around ts-notification-service" → subgraph 1.000

### Rows where the pipeline and the planner differ

- `Which services does accounts-db send requests to?` expected [dependencies-of]: planner none [], pipeline correct (accepted-correct)
- `what does accounts-db call? include everything those call in turn, all of it` expected [startup-needs]: planner correct [startup-needs], pipeline wrong (accepted-wrong)
- `what does ts-payment-service call? include everything those call in turn, all of it` expected [startup-needs]: planner correct [startup-needs], pipeline wrong (accepted-wrong)
- `Which services does ts-food-service call? List all of them including the ones they call as well.` expected [startup-needs]: planner correct [startup-needs], pipeline wrong (accepted-wrong)
- `what does ts-food-service call? include everything those call in turn, all of it` expected [startup-needs]: planner correct [startup-needs], pipeline wrong (accepted-wrong)
- `All the services that ts-route-service depends on, as well as all the dependencies of those services.` expected [startup-needs]: planner correct [startup-needs], pipeline wrong (accepted-wrong)
- `All the services that ts-ui-dashboard depends on, as well as all the dependencies of those services.` expected [startup-needs]: planner correct [startup-needs], pipeline wrong (accepted-wrong)
- `every service on any call chain that ends at ts-basic-service?` expected [impact-of]: planner none [], pipeline wrong (accepted-wrong)
- `Which services are in the entire dependency chain that depends on ts-config-service, if we want to stop ts-config-service for maintenance?` expected [impact-of]: planner correct [impact-of], pipeline wrong (accepted-wrong)
