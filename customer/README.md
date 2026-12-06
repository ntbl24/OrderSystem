# Customer service

The service listens on port `8089`, uses the `/customer` context path, and stores customer data
in PostgreSQL. Set `CUSTOMER_DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` to override the local
database defaults. Requests require a bearer token.

## Endpoints

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/customers/{customerId}` | Read a customer by customer ID |
| `GET` | `/customers` | List customers with `page` and `size` pagination |
| `GET` | `/customers/me` | Read the authenticated user's customer |
| `PUT` | `/customers/me` | Update first name, last name, date of birth, and city |
| `PUT` | `/customers/me/avatar` | Upload and set the customer avatar |
| `GET` | `/customers/search?query=...` | Search username, email, name, or city |
| `POST` | `/internal/customers` | Create a customer for a user (service-to-service) |
| `GET` | `/internal/customers/user/{userId}` | Read a customer by user ID (service-to-service) |

List and search responses are paginated; page size is capped at 100. Internal endpoints remain
authenticated and are intended for calls between services. The public gateway route is
`/api/v1/customer/**`. User ID, username, and email come from Identity during internal customer
creation; the self-update endpoint changes only first name, last name, date of birth, and city.

## Application structure

The web adapters depend on inbound use-case ports, and application services depend on the
customer repository and current-user outbound ports. Read operations are isolated in
`CustomerQueryService`; customer creation, personal-detail updates, and avatar updates each have
their own application service. `SecurityContextCurrentUserAdapter` keeps Spring Security
context access out of application services.
