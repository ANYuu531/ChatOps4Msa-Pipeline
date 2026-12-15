# NLI gate on the router's confident English routes

model `cross-encoder/nli-deberta-v3-small`, candidates: siblings

| set | confident | wrong | gate keeps | wrong kept | right sent on | wrong caught |
|---|---|---|---|---|---|---|
| 0914 (calibration) | 19 | 0 | 16 | 0 | 3 | 0 |
| fresh (calibration) | 15 | 0 | 12 | 0 | 3 | 0 |
| calib-en (calibration) | 60 | 0 | 50 | 0 | 10 | 0 |
| hard (development) | 14 | 0 | 13 | 0 | 1 | 0 |
| hard2 (development) | 9 | 0 | 7 | 0 | 2 | 0 |
| hard3 (development) | 8 | 0 | 8 | 0 | 0 | 0 |
| capability (development) | 92 | 5 | 69 | 5 | 23 | 0 |
| direction (development) | 46 | 0 | 20 | 0 | 26 | 0 |
| parallel (development) | 95 | 12 | 52 | 6 | 37 | 6 |
| all | 358 | 17 | 247 | 11 | 105 | 6 |

236 NLI calls, 137 ms each on CPU.

## Wrong routes and routes the gate sent on

- 0914: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | how far does a failure in ts-seat-service propagate?
- 0914: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | before starting transactionhistory, what needs to be healthy?
- 0914: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | what does queue-master require to be available at boot?
- fresh: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | What has to be up and healthy already before balancereader will boot cleanly?
- fresh: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | Suppose ts-auth-service is out for an hour, what ends up broken further up the chain, including indirectly?
- fresh: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | Which prerequisites need to be running first so that ts-cancel-service can come up without crash-looping?
- calib-en: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | What needs to be up before ledgerwriter can start?
- calib-en: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | What directly depends on ts-auth-service?
- calib-en: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | If ts-route-service crashes, what else stops working?
- calib-en: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | What would be affected, all the way up the chain, if ts-seat-service changes its interface?
- calib-en: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | What has to be running before ts-travel-service starts?
- calib-en: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | For a clean start of ts-rebook-service, what do I need to bring up first?
- calib-en: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | Who uses catalogue?
- calib-en: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | What must be up before orders can start?
- calib-en: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | What does queue-master need in place before it boots?
- calib-en: router uncovered (right, expected uncovered), NLI observed-edges -> sent on | What dependencies remain untested after the traffic run?
- hard: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | before ts-rebook-service comes up what needs to already be running
- hard2: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | what has to be up before ledgerwriter works, i mean its prerequisites not the things that depend on it
- hard2: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | what needs to be running before ts-travel-plan-service can serve anything, whole chain
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who calls frontend, not who frontend calls
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who calls accounts-db, not who accounts-db calls
- capability: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | who is contacts calling
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who is calling contacts
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who is calling transactionhistory
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who directly depends on contacts
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who directly depends on accounts-db
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who calls userservice directly
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who calls ledger-db directly
- capability: router db-users (WRONG, expected dependents-of), NLI db-users -> kept | who calls ldger-db directly
- capability: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | what needs to be running before frontend can start
- capability: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | what needs to be running before transactionhistory can start
- capability: router path (WRONG, expected none), NLI path -> kept | write a NetworkPolicy so only transactionhistory can reach userservice
- capability: router path (WRONG, expected none), NLI path -> kept | write a NetworkPolicy so only transactionhistory can reach balancereader
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who calls ts-order-service, not who ts-order-service calls
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who is calling ts-ui-dashboard
- capability: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | who is ts-payment-service calling
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who is calling ts-payment-service
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who directly depends on ts-cancel-service
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who directly depends on ts-inside-payment-service
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who calls ts-station-service directly
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who calls ts-preserve-service directly
- capability: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | what needs to be running before ts-seat-service can start
- capability: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | what needs to be running before ts-seat-sevice can start
- capability: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | what needs to be running before ts-cancel-service can start
- capability: router path (WRONG, expected none), NLI path -> kept | write a NetworkPolicy so only ts-price-service can reach ts-seat-service
- capability: router path (WRONG, expected none), NLI path -> kept | write a NetworkPolicy so only ts-price-service can reach ts-food-service
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | which services call ts-basic-service
- direction: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | who is contacts calling?
- direction: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who is calling contacts?
- direction: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | who is contacts calling?
- direction: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who is calling contacts?
- direction: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | which services rely on transactionhistory directly
- direction: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | which services rely on transactionhistory directly
- direction: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who calls ledger-db directly?
- direction: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | who calls ledger-db, directly or indirectly?
- direction: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who calls balancereader directly?
- direction: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | who calls balancereader, directly or indirectly?
- direction: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | who depends on transactionhistory all the way up the chain
- direction: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | who depends on userservice all the way up the chain
- direction: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | before booting userservice, what has to be up? include dependencies of dependencies
- direction: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | who is ts-config-service calling?
- direction: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who is calling ts-config-service?
- direction: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who is calling ts-food-service?
- direction: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | which services rely on ts-basic-service directly
- direction: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | which services rely on ts-user-service directly
- direction: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who calls ts-gateway-service directly?
- direction: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | who calls ts-gateway-service, directly or indirectly?
- direction: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who calls ts-seat-service directly?
- direction: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | who calls ts-seat-service, directly or indirectly?
- direction: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | who depends on ts-travel-service all the way up the chain
- direction: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | who depends on ts-user-service all the way up the chain
- direction: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | before booting ts-station-service, what has to be up? include dependencies of dependencies
- direction: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | before booting ts-route-service, what has to be up? include dependencies of dependencies
- parallel: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | what services are called by contacts?
- parallel: router dependencies-of (WRONG, expected dependents-of), NLI dependents-of -> sent on | what services is contacts called by?
- parallel: router dependencies-of (WRONG, expected dependents-of), NLI dependencies-of -> kept | what services is balancereader called by?
- parallel: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | which services does ledger-db send requests to?
- parallel: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | which services does accounts-db send requests to?
- parallel: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | what other services does accounts-db use?
- parallel: router dependents-of (WRONG, expected dependencies-of), NLI dependents-of -> kept | transactionhistory is a client of which services?
- parallel: router dependents-of (WRONG, expected dependencies-of), NLI dependents-of -> kept | accounts-db is a client of which services?
- parallel: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | which services are depended on by ledgerwriter?
- parallel: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | which services does accounts-db reach out to?
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who's calling contacts?
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | what depends on balancereader?
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | what depends on ledger-db?
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | what services rely on ledgerwriter?
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | which services call balancereader directly?
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | which services call userservice directly?
- parallel: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | for userservice to run, what's everything that has to exist behind it?
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | what directly depends on ledger-db? i'm not asking what ledger-db depends on
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | what directly depends on balancereader? i'm not asking what balancereader depends on
- parallel: router impact-of (WRONG, expected path), NLI impact-of -> kept | if accounts-db goes down, does ledgerwriter get affected?
- parallel: router impact-of (WRONG, expected path), NLI dependents-of -> sent on | if userservice goes down, does contacts get affected?
- parallel: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | what services are called by ts-config-service?
- parallel: router dependencies-of (WRONG, expected dependents-of), NLI dependents-of -> sent on | what services is ts-config-service called by?
- parallel: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | what services are called by ts-price-service?
- parallel: router dependencies-of (WRONG, expected dependents-of), NLI dependents-of -> sent on | what services is ts-price-service called by?
- parallel: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | which services does ts-payment-service send requests to?
- parallel: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | which services does ts-user-service send requests to?
- parallel: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | what other services does ts-user-service use?
- parallel: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | what other services does ts-payment-service use?
- parallel: router dependents-of (WRONG, expected dependencies-of), NLI dependents-of -> kept | ts-gateway-service is a client of which services?
- parallel: router dependents-of (WRONG, expected dependencies-of), NLI dependents-of -> kept | ts-route-service is a client of which services?
- parallel: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | which services are depended on by ts-seat-service?
- parallel: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | which services are depended on by ts-payment-service?
- parallel: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | which services does ts-payment-service reach out to?
- parallel: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | which services does ts-price-service reach out to?
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who's calling ts-auth-service?
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who's calling ts-config-service?
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | what depends on ts-preserve-service?
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | what depends on ts-gateway-service?
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | which services call ts-basic-service directly?
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | which services call ts-notification-service directly?
- parallel: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | for ts-travel-service to run, what's everything that has to exist behind it?
- parallel: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | for ts-gateway-service to run, what's everything that has to exist behind it?
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | what directly depends on ts-inside-payment-service? i'm not asking what ts-inside-payment-service depends on
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | what directly depends on ts-seat-service? i'm not asking what ts-seat-service depends on
- parallel: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | before bringing ts-gateway-service up on its own, what needs to be running first? dependencies of dependencies count
- parallel: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | before bringing ts-config-service up on its own, what needs to be running first? dependencies of dependencies count
- parallel: router impact-of (WRONG, expected path), NLI dependents-of -> sent on | if ts-inside-payment-service goes down, does ts-user-service get affected?
- parallel: router impact-of (WRONG, expected path), NLI dependents-of -> sent on | if ts-travel-service goes down, does ts-inside-payment-service get affected?
