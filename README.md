# Treasury Billing Service

A small backend that works out what a bank's business customers owe each month for treasury services. It records wires, cheques and ACH payments, applies a price list and an earnings credit, and produces one invoice per customer per month.

There is no login, no payment collection, no tax, and no connection to a real bank. Amounts in the API are plain decimal money: the service does not store a currency. The web UI shows those amounts in rupees.

The UI is a separate React app in `ui/`, written in JavaScript. It is not part of the WAR. Prices are still set through the API. A Prices screen is left for later.

The monthly fee is charged even when a customer has no transactions. A transaction dated in a month that already has an invoice is rejected. It is not moved to the next month. Replacing the average balance of a billed month is rejected for the same reason: the invoice must stay explainable from the figures that were saved.

## Architecture

One Spring Boot application. Four layers, and each layer has one job.

```
HTTP request
    web            controllers and request checks
    service        one class per use case
    calculation    billing maths, pure Java, no database
    domain         the tables
    repository     the queries
         |
    PostgreSQL
```

| Package | What lives there |
| --- | --- |
| `web` | REST controllers. They do not calculate money and they do not touch the database. |
| `service` | Create a customer, record a payment, set a price, run a month. |
| `calculation` | `BillingCalculator`. Counts, prices, a balance and a rate go in. An invoice draft comes out. |
| `domain` / `repository` | JPA entities and Spring Data queries. |

A billing run does three things:

1. Load the fee for each charge type and the credit rate that are in effect on the first day of the month. If either is missing, the run stops and nothing is saved.
2. For each customer, in its own database transaction, lock that customer, and either return the invoice that already exists or count the payments, read the balance, calculate, and save the invoice with its lines.
3. If one customer fails, record that customer under `failed` and continue with the next customer. A new invoice goes in `created`. An invoice that was already there goes in `existing`.

Two runs for the same month cannot create two invoices. The customer row is locked while that customer is billed, and the `invoice` table has a unique constraint on customer and month. The second run reports the invoice the first run saved as already existing.

An issued invoice is a snapshot. Each line stores the unit price used at the time. Changing a price later does not rewrite old lines. The new price is used on the first day it is in effect, which is always the first day of a month.

## Billing rules

1. Transaction charge = number of payments of that type × the fee for that type.
2. Gross = transaction charges + the monthly fee.
3. Earnings credit = average balance × annual rate ÷ 12.
4. Amount due = gross − credit, and never below zero. Credit that is not used does not carry into the next month.
5. No recorded balance means the credit is zero.
6. Every money figure on a line, and the credit, is rounded half-up to 2 decimal places. The type is `BigDecimal`.

Worked example. 10 wires at 25, 40 cheques at 5, and a monthly fee of 500:

| Line | Quantity | Unit price | Total |
| --- | --- | --- | --- |
| Wire transfers | 10 | 25.00 | 250.00 |
| Cheques | 40 | 5.00 | 200.00 |
| ACH payments | 0 | (the ACH fee) | 0.00 |
| Monthly account fee | 1 | 500.00 | 500.00 |

Gross is 950. An average balance of 120,000 at 3% a year earns `120000 × 0.03 / 12 = 300`. The amount due is 650.

The annual rate in the API is a fraction: `0.03` means 3% a year.

## Run it locally

Everything used here is free: Eclipse Temurin JDK 17, Apache Maven, Spring Boot, Hibernate, Flyway, and PostgreSQL.

1. Install [Eclipse Temurin 17](https://adoptium.net/temurin/releases/?version=17) and make sure `java -version` prints 17.
2. From this directory, start PostgreSQL:

```powershell
docker compose up -d --wait
```

The database is `treasury`, user `treasury`, password `treasury`, on port 5432. That password is for this local database only.

3. Start the API:

```powershell
.\mvnw.cmd spring-boot:run
```

The API listens on <http://localhost:8080>. On the first start, Flyway creates the tables.

4. In another terminal, start the web UI:

```powershell
cd ui
npm install
npm run dev
```

Open <http://localhost:5173>. Vite proxies API calls for `/customers`, `/invoices`, `/billing-runs`, `/prices` and `/credit-rates` to the API. A normal page load of those paths still shows the React app. Spring Boot also allows the browser origin `http://localhost:5173` if the page calls the API directly. The side menu links to Customers and Billing. Running billing asks for confirmation first.

### The worked example

```powershell
curl -s -X POST http://localhost:8080/customers -H "Content-Type: application/json" -d "{\"name\":\"Northwind Traders\"}"
curl -s -X POST http://localhost:8080/prices -H "Content-Type: application/json" -d "{\"type\":\"WIRE\",\"amount\":25.00,\"effectiveFrom\":\"2026-01-01\"}"
curl -s -X POST http://localhost:8080/prices -H "Content-Type: application/json" -d "{\"type\":\"CHEQUE\",\"amount\":5.00,\"effectiveFrom\":\"2026-01-01\"}"
curl -s -X POST http://localhost:8080/prices -H "Content-Type: application/json" -d "{\"type\":\"ACH\",\"amount\":1.00,\"effectiveFrom\":\"2026-01-01\"}"
curl -s -X POST http://localhost:8080/prices -H "Content-Type: application/json" -d "{\"type\":\"MONTHLY\",\"amount\":500.00,\"effectiveFrom\":\"2026-01-01\"}"
curl -s -X POST http://localhost:8080/credit-rates -H "Content-Type: application/json" -d "{\"annualRate\":0.03,\"effectiveFrom\":\"2026-01-01\"}"
```

Record 10 wires and 40 cheques dated in January, then:

```powershell
curl -s -X PUT http://localhost:8080/customers/1/balances/2026-01 -H "Content-Type: application/json" -d "{\"averageBalance\":120000.00}"
curl -s -X POST http://localhost:8080/billing-runs -H "Content-Type: application/json" -d "{\"month\":\"2026-01\"}"
```

Calling the billing run again returns that invoice under `existing`. It does not create a second one. The same steps can be done in the web UI after the prices and the credit rate exist.

## API

| Method and path | Purpose |
| --- | --- |
| `POST /customers` | Create a customer. Body: `{"name":"Northwind Traders"}` |
| `GET /customers?name=` | List customers, ordered by name. `name` is optional and matches anywhere in the name, ignoring case. A blank value lists everyone. |
| `GET /customers/{id}` | View a customer |
| `POST /customers/{id}/transactions` | Record a payment. Body: `{"type":"WIRE","amount":1000.00,"date":"2026-01-15"}`. Type is `WIRE`, `CHEQUE` or `ACH`. Amount must be positive and have at most 2 decimal places. |
| `GET /customers/{id}/transactions` | List that customer's payments, newest date first |
| `PUT /customers/{id}/balances/{month}` | Set the average balance. Month is `YYYY-MM`. Body: `{"averageBalance":120000.00}` |
| `GET /customers/{id}/balances/{month}` | View the average balance for that month |
| `POST /prices` | Add a fee. Body: `{"type":"WIRE","amount":25.00,"effectiveFrom":"2026-01-01"}`. Type is `WIRE`, `CHEQUE`, `ACH` or `MONTHLY`. `effectiveFrom` must be the first day of a month. |
| `POST /credit-rates` | Add a rate. Body: `{"annualRate":0.03,"effectiveFrom":"2026-01-01"}` |
| `POST /billing-runs` | Bill every customer for a month. Body: `{"month":"2026-01"}`. Returns `created`, `existing` and `failed`. |
| `GET /customers/{id}/invoices` | List that customer's invoices, newest month first |
| `GET /invoices/{id}` | View one invoice, including its lines |

Errors are JSON: `{"status":400,"error":"Bad Request","message":"..."}`.

| Status | When |
| --- | --- |
| 400 | Missing or invalid input, or a billing month whose prices or credit rate are not set |
| 404 | Unknown customer or invoice, or a month with no average balance recorded |
| 409 | A payment or balance for a month that already has an invoice, or a price or rate that already starts on that date |

`POST /billing-runs` returns 200 even when one customer fails. That customer is in `failed`, and the other customers are still billed. Run the same month again to pick up anyone who was missed. A customer created after a month was billed is included the next time that month is run. A missing balance is a different 404 from an unknown customer: `No average balance is recorded for 2026-02`.

## Tests

```powershell
.\mvnw.cmd test
```

The billing rules are tested without a database. The flow tests use PostgreSQL through Testcontainers, so Docker needs to be running. On Windows, if Maven reports that it cannot find Docker, point it at Docker Desktop and run the tests again:

```powershell
$env:DOCKER_HOST = "npipe:////./pipe/dockerDesktopLinuxEngine"
.\mvnw.cmd test
```

They cover:

- the worked example
- no transactions (monthly fee still applies)
- no balance (credit is zero)
- credit larger than the gross total (amount due is zero, and the unused credit does not carry forward)
- running a month twice returns the same invoice
- two runs at the same time leave one invoice per customer
- a price change leaves an issued invoice unchanged
- a payment in a billed month is rejected
- listing and searching customers, listing payments, and reading a month's balance
- a second billing run reports the invoice as already existing, and two runs at the same time produce one created invoice and one existing invoice

This is separate, because it loads 1,000 customers and 100,000 payments:

```powershell
.\mvnw.cmd test -Pperformance
```

That run must finish the billing itself in under one minute. The count of each customer's payments is done in the database, under the customer lock, so the 100,000 rows are not loaded into memory.

## Tomcat

The project is a WAR. `spring-boot:run` uses an embedded server for local work. To deploy it:

```powershell
.\mvnw.cmd -DskipTests package
```

Copy `target\treasury-billing.war` to Tomcat 10.1 as `webapps\ROOT.war`, then start Tomcat. Tomcat 10.1 matches Spring Boot 3 (Jakarta EE 10). Tomcat 9 will not load this WAR. Deploying it under another file name prefixes every path with that name.

Set Tomcat's database environment to the same URL, user and password as `src/main/resources/application.yml`, or change that file before packaging. The app refuses to start if the schema does not match the entities (`ddl-auto: validate`).

## Jenkins and the ZAP scan

`Jenkinsfile` is the pipeline:

1. `./mvnw -B clean verify` builds the WAR and runs the tests.
2. The WAR is archived.
3. If `RUN_ZAP=true`, `scripts/zap-baseline.sh` starts PostgreSQL, starts the API, and runs the OWASP ZAP baseline scan. The agent needs Docker. Warnings (ZAP code 2) do not fail the build. A ZAP failure (code 1) does. The report is `zap-report.html`.

On this Windows machine the same scan is:

```powershell
.\scripts\zap-baseline.ps1
```

Read the report before treating the scan as done. Version 1 has no login, so ZAP will report that the API is open. That is a product decision, not a missed header. The service sets `X-Content-Type-Options`, `X-Frame-Options`, `Content-Security-Policy`, `Referrer-Policy` and `Cache-Control: no-store`. Queries go through JPA, so values from a request are not concatenated into SQL.

## Layout

```
pom.xml
docker-compose.yml          local PostgreSQL
Jenkinsfile
src/main/java/com/treasury/billing
    web/                    REST
    service/                use cases, including the per-customer invoice write
    calculation/            BillingCalculator
    domain/                 entities
    repository/             Spring Data
    money/                  amount and month checks
    error/                  400, 404 and 409
src/main/resources/db/migration/V1__schema.sql
src/test/java               calculator tests, loop tests, and PostgreSQL flow tests
ui/                         React screens (JavaScript), started with npm run dev
```

Start with `BillingCalculator`, then `CustomerInvoiceWriter`, then `BillingRunService`. Those three files are the billing design.
