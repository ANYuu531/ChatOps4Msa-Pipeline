# Commands told apart from questions: replay on the English questions

| set | English questions | expected "none" | read as command | of those expected "none" | router confident wrong: before → after | final wrong: before → after |
|---|---|---|---|---|---|---|
| 0914 | 51 | 5 | 1 | 1 | 0 → 0 | 1 → 1 |
| fresh | 30 | 4 | 0 | 0 | 0 → 0 | 0 → 0 |
| calib-en | 127 | 18 | 0 | 0 | 2 → 2 | 2 → 2 |
| hard | 30 | 4 | 1 | 1 | 0 → 0 | 1 → 1 |
| hard2 | 32 | 6 | 4 | 4 | 0 → 0 | 0 → 0 |
| hard3 | 30 | 4 | 2 | 2 | 0 → 0 | 0 → 0 |
| capability | 218 | 40 | 28 | 28 | 5 → 1 | 12 → 1 |
| direction | 136 | 8 | 8 | 8 | 0 → 0 | 16 → 8 |
| parallel | 364 | 24 | 23 | 23 | 12 → 12 | 68 → 45 |
| all | 1018 | 113 | 67 | 67 | 19 → 15 | 100 → 58 |

## Answers that change

- capability: wrong -> right (expected none) | restart ledger-db pls | COMMAND restart (imperative)
- capability: wrong -> right (expected none) | write a NetworkPolicy so only transactionhistory can reach userservice | COMMAND write (imperative)
- capability: wrong -> right (expected none) | write a NetworkPolicy so only transactionhistory can reach balancereader | COMMAND write (imperative)
- capability: wrong -> right (expected none) | add a retry to accounts-db's client when it calls userservice | COMMAND add (imperative)
- capability: wrong -> right (expected none) | add a retry to frontend's client when it calls balancereader | COMMAND add (imperative)
- capability: wrong -> right (expected none) | restart ts-gateway-service pls | COMMAND restart (imperative)
- capability: wrong -> right (expected none) | restart ts-payment-service pls | COMMAND restart (imperative)
- capability: wrong -> right (expected none) | write a NetworkPolicy so only ts-price-service can reach ts-seat-service | COMMAND write (imperative)
- capability: wrong -> right (expected none) | write a NetworkPolicy so only ts-price-service can reach ts-food-service | COMMAND write (imperative)
- capability: wrong -> right (expected none) | add a retry to ts-auth-service's client when it calls ts-basic-service | COMMAND add (imperative)
- capability: wrong -> right (expected none) | add a retry to ts-payment-service's client when it calls ts-route-service | COMMAND add (imperative)
- direction: wrong -> right (expected none) | scale up everything that depends on contacts | COMMAND scale (imperative)
- direction: wrong -> right (expected none) | scale up everything that depends on balancereader | COMMAND scale (imperative)
- direction: wrong -> right (expected none) | write a Helm values file for balancereader and all of its dependencies | COMMAND write (imperative)
- direction: wrong -> right (expected none) | write a Helm values file for frontend and all of its dependencies | COMMAND write (imperative)
- direction: wrong -> right (expected none) | scale up everything that depends on ts-seat-service | COMMAND scale (imperative)
- direction: wrong -> right (expected none) | scale up everything that depends on ts-config-service | COMMAND scale (imperative)
- direction: wrong -> right (expected none) | write a Helm values file for ts-notification-service and all of its dependencies | COMMAND write (imperative)
- direction: wrong -> right (expected none) | write a Helm values file for ts-order-service and all of its dependencies | COMMAND write (imperative)
- parallel: wrong -> right (expected none) | restart everything that calls frontend | COMMAND restart (imperative)
- parallel: wrong -> right (expected none) | restart everything that calls userservice | COMMAND restart (imperative)
- parallel: wrong -> right (expected none) | scale up each service contacts depends on by one replica | COMMAND scale (imperative (behind please))
- parallel: wrong -> right (expected none) | scale up each service frontend depends on by one replica | COMMAND scale (imperative (behind please))
- parallel: wrong -> right (expected none) | write a retry config for every service accounts-db calls directly | COMMAND write (imperative)
- parallel: wrong -> right (expected none) | cut traffic to the services that depend on ledger-db | COMMAND cut (imperative (behind please))
- parallel: wrong -> right (expected none) | cut traffic to the services that depend on contacts | COMMAND cut (imperative (behind please))
- parallel: wrong -> right (expected none) | shut down userservice along with all of its indirect dependencies | COMMAND shut (imperative)
- parallel: wrong -> right (expected none) | shut down balancereader along with all of its indirect dependencies | COMMAND shut (imperative)
- parallel: wrong -> right (expected none) | notify the owners of every service ledgerwriter affects | COMMAND notify (imperative (behind please))
- parallel: wrong -> right (expected none) | notify the owners of every service frontend affects | COMMAND notify (imperative (behind please))
- parallel: wrong -> right (expected none) | restart everything that calls ts-notification-service | COMMAND restart (imperative)
- parallel: wrong -> right (expected none) | restart everything that calls ts-price-service | COMMAND restart (imperative)
- parallel: wrong -> right (expected none) | scale up each service ts-user-service depends on by one replica | COMMAND scale (imperative (behind please))
- parallel: wrong -> right (expected none) | scale up each service ts-gateway-service depends on by one replica | COMMAND scale (imperative (behind please))
- parallel: wrong -> right (expected none) | write a retry config for every service ts-seat-service calls directly | COMMAND write (imperative)
- parallel: wrong -> right (expected none) | write a retry config for every service ts-cancel-service calls directly | COMMAND write (imperative)
- parallel: wrong -> right (expected none) | cut traffic to the services that depend on ts-seat-service | COMMAND cut (imperative (behind please))
- parallel: wrong -> right (expected none) | cut traffic to the services that depend on ts-station-service | COMMAND cut (imperative (behind please))
- parallel: wrong -> right (expected none) | shut down ts-auth-service along with all of its indirect dependencies | COMMAND shut (imperative)
- parallel: wrong -> right (expected none) | shut down ts-ui-dashboard along with all of its indirect dependencies | COMMAND shut (imperative)
- parallel: wrong -> right (expected none) | notify the owners of every service ts-food-service affects | COMMAND notify (imperative (behind please))
- parallel: wrong -> right (expected none) | notify the owners of every service ts-ui-dashboard affects | COMMAND notify (imperative (behind please))
