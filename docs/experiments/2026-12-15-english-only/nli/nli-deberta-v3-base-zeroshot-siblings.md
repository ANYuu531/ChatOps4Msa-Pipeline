# NLI gate on the router's confident English routes

model `MoritzLaurer/deberta-v3-base-zeroshot-v2.0`, candidates: siblings

| set | confident | wrong | gate keeps | wrong kept | right sent on | wrong caught |
|---|---|---|---|---|---|---|
| 0914 (calibration) | 19 | 0 | 19 | 0 | 0 | 0 |
| fresh (calibration) | 15 | 0 | 13 | 0 | 2 | 0 |
| calib-en (calibration) | 60 | 0 | 55 | 0 | 5 | 0 |
| hard (development) | 14 | 0 | 14 | 0 | 0 | 0 |
| hard2 (development) | 9 | 0 | 9 | 0 | 0 | 0 |
| hard3 (development) | 8 | 0 | 8 | 0 | 0 | 0 |
| capability (development) | 92 | 5 | 81 | 5 | 11 | 0 |
| direction (development) | 46 | 0 | 28 | 0 | 18 | 0 |
| parallel (development) | 95 | 12 | 65 | 9 | 27 | 3 |
| all | 358 | 17 | 292 | 14 | 63 | 3 |

236 NLI calls, 607 ms each on CPU.

## Wrong routes and routes the gate sent on

- fresh: router startup-needs (right, expected startup-needs), NLI impact-of -> sent on | What has to be up and healthy already before balancereader will boot cleanly?
- fresh: router startup-needs (right, expected startup-needs), NLI dependencies-of -> sent on | Which prerequisites need to be running first so that ts-cancel-service can come up without crash-looping?
- calib-en: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | Which components does transactionhistory depend on?
- calib-en: router dependents-of (right, expected dependents-of), NLI impact-of -> sent on | Which services depend on contacts?
- calib-en: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | What directly depends on ts-auth-service?
- calib-en: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | What would be affected, all the way up the chain, if ts-seat-service changes its interface?
- calib-en: router startup-needs (right, expected startup-needs), NLI impact-of -> sent on | For a clean start of ts-rebook-service, what do I need to bring up first?
- capability: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | who is contacts calling
- capability: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | who is transactionhistory calling
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who directly depends on accounts-db
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who calls userservice directly
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who calls ledger-db directly
- capability: router db-users (WRONG, expected dependents-of), NLI db-users -> kept | who calls ldger-db directly
- capability: router path (WRONG, expected none), NLI path -> kept | write a NetworkPolicy so only transactionhistory can reach userservice
- capability: router path (WRONG, expected none), NLI path -> kept | write a NetworkPolicy so only transactionhistory can reach balancereader
- capability: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | who is ts-ui-dashboard calling
- capability: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | who is ts-payment-service calling
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who directly depends on ts-cancel-service
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who directly depends on ts-inside-payment-service
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who calls ts-station-service directly
- capability: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who calls ts-preserve-service directly
- capability: router path (WRONG, expected none), NLI path -> kept | write a NetworkPolicy so only ts-price-service can reach ts-seat-service
- capability: router path (WRONG, expected none), NLI path -> kept | write a NetworkPolicy so only ts-price-service can reach ts-food-service
- direction: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | who is contacts calling?
- direction: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | who is contacts calling?
- direction: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | which services does transactionhistory rely on directly
- direction: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | which services does transactionhistory rely on directly
- direction: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who calls ledger-db directly?
- direction: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | who calls ledger-db, directly or indirectly?
- direction: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | who calls balancereader directly?
- direction: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | who calls balancereader, directly or indirectly?
- direction: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | who depends on transactionhistory all the way up the chain
- direction: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | who depends on userservice all the way up the chain
- direction: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | who is ts-config-service calling?
- direction: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | who is ts-food-service calling?
- direction: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | which services does ts-basic-service rely on directly
- direction: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | which services does ts-user-service rely on directly
- direction: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | who calls ts-gateway-service, directly or indirectly?
- direction: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | who calls ts-seat-service, directly or indirectly?
- direction: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | who depends on ts-travel-service all the way up the chain
- direction: router impact-of (right, expected impact-of), NLI dependents-of -> sent on | who depends on ts-user-service all the way up the chain
- parallel: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | which services does balancereader call?
- parallel: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | which services does ledger-db call?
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
- parallel: router dependents-of (right, expected dependents-of), NLI impact-of -> sent on | what depends on balancereader?
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | which services call balancereader directly?
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | what directly depends on ledger-db? i'm not asking what ledger-db depends on
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | what directly depends on balancereader? i'm not asking what balancereader depends on
- parallel: router impact-of (WRONG, expected path), NLI impact-of -> kept | if accounts-db goes down, does ledgerwriter get affected?
- parallel: router impact-of (WRONG, expected path), NLI impact-of -> kept | if userservice goes down, does contacts get affected?
- parallel: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | which services does ts-food-service call?
- parallel: router dependencies-of (right, expected dependencies-of), NLI dependents-of -> sent on | which services does ts-price-service call?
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
- parallel: router dependents-of (right, expected dependents-of), NLI impact-of -> sent on | what depends on ts-preserve-service?
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | what directly depends on ts-inside-payment-service? i'm not asking what ts-inside-payment-service depends on
- parallel: router dependents-of (right, expected dependents-of), NLI dependencies-of -> sent on | what directly depends on ts-seat-service? i'm not asking what ts-seat-service depends on
- parallel: router impact-of (WRONG, expected path), NLI impact-of -> kept | if ts-inside-payment-service goes down, does ts-user-service get affected?
- parallel: router impact-of (WRONG, expected path), NLI impact-of -> kept | if ts-travel-service goes down, does ts-inside-payment-service get affected?
