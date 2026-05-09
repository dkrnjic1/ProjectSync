# Task 7 – API Gateway and JWT Security

## Overview

In this task, an API Gateway and JWT-based authentication system were implemented for the microservice application.

The main goal was to make the API Gateway the central entry point for external requests and to handle authentication before requests are forwarded to individual microservices.

All external requests go through:

```text
http://localhost:8080
```

The gateway then routes requests to the correct service using Eureka service discovery.

---

In task 4-5 we have demonstrated client-side load balancing in a microservices architecture using Spring Cloud. The system consists of multiple instances of a user-service, a communication-service that acts as a client, and a Eureka Server used for service discovery. The goal is to verify that incoming requests are distributed across multiple service instances and to measure the distribution.
The testing system contains the following components:
## Implemented Services

The task includes the following services:

```text
eureka
api-gateway
user-service
project-service
billing-service
communication-service
```

The `api-gateway` is registered as a Eureka client and uses service names instead of hardcoded URLs.

Examples:

```text
lb://user-service
lb://project-service
lb://billing-service
lb://communication-service
```

This makes routing more flexible and better suited for a microservice architecture.

---

## API Gateway Routing

Gateway routes are configured in:

```text
api-gateway/src/main/resources/application.properties
```

Main routes:

| Path | Service |
|---|---|
| `/api/auth/**` | `user-service` |
| `/api/users/**` | `user-service` |
| `/api/roles/**` | `user-service` |
| `/api/projects/**` | `project-service` |
| `/api/tasks/**` | `project-service` |
| `/api/invoices/**` | `billing-service` |
| `/api/comments/**` | `communication-service` |
| `/api/notifications/**` | `communication-service` |

This allows the client to use one port and one entry point instead of directly calling every microservice.

---

## Authentication

Authentication is implemented in `user-service`.

Main file:

```text
user-service/src/main/java/ba/etf/nwt/userservice/controller/AuthController.java
```

Login endpoint:

```http
POST /api/auth/login
```

When the user sends valid login credentials, the service generates a JWT token.

The token contains:

```text
email
userId
role
issuedAt
expiration
```

The token is then used in protected requests through the `Authorization` header:

```http
Authorization: Bearer <token>
```

---

## JWT Validation in API Gateway

Token validation is handled in the API Gateway.

Main file:

```text
api-gateway/src/main/java/ba/etf/nwt/apigateway/filter/JwtAuthenticationFilter.java
```

The gateway checks every protected request and validates:

```text
whether the token exists
whether the token has a valid signature
whether the token is expired
whether the token has been revoked after logout
```

If the token is missing, invalid, expired, or revoked, the request is rejected with:

```http
401 Unauthorized
```

If the token is valid, the request is forwarded to the target microservice.

The gateway also forwards user information through headers:

```text
X-User-Email
X-User-Role
X-User-Id
```

This allows other services to know which user made the request.

---

## Logout and Token Revocation

Logout is implemented with token invalidation.

Logout endpoint:

```http
POST /api/auth/logout
```

When a user logs out, the current token is saved in the database table for revoked tokens.

Implemented files:

```text
user-service/src/main/java/ba/etf/nwt/userservice/entity/RevokedToken.java
user-service/src/main/java/ba/etf/nwt/userservice/repository/RevokedTokenRepository.java
```

This means that a token becomes invalid immediately after logout, even if it has not expired yet.

The gateway checks token validity by calling the `user-service` validation endpoint.

---

## Role Handling

User roles already exist inside `user-service`.

During login, the user role is added to the JWT token. The API Gateway extracts that role and forwards it to other services using:

```text
X-User-Role
```

In this version, roles are included in the authentication flow, but detailed permission rules for every endpoint are not fully implemented in each microservice. The focus of this task is centralized authentication, gateway validation, and logout invalidation.

---

## Security Approach

A centralized security approach was used.

The API Gateway is responsible for:

```text
checking incoming requests
validating JWT tokens
blocking unauthorized requests
forwarding valid requests to services
```

The `user-service` is responsible for:

```text
checking login credentials
generating JWT tokens
handling logout
storing revoked tokens
validating token status
```

This approach was chosen because it avoids repeating the same authentication logic in every microservice and keeps the system easier to maintain.

---

## Important Files

| File | Purpose |
|---|---|
| `api-gateway/application.properties` | Gateway routes, Eureka config, JWT config |
| `JwtAuthenticationFilter.java` | Validates JWT tokens in the gateway |
| `SecurityConfig.java` in `api-gateway` | Configures gateway security behavior |
| `WebClientConfig.java` | Enables gateway communication with `user-service` |
| `AuthController.java` | Handles login, logout, and token validation |
| `RevokedToken.java` | Entity for invalidated tokens |
| `RevokedTokenRepository.java` | Repository for checking revoked tokens |
| `SecurityConfig.java` in `user-service` | Configures security rules for auth endpoints |

---

All services register with Eureka using their service name (user-service) instead of fixed IP addresses or ports.
Since both service instances return identical responses, it was not possible to determine which instance handled each request.
To solve this, a custom HTTP filter was introduced in the user-service.
A custom Servlet Filter was implemented inside each user-service instance to intercept every incoming request, retrieve the port of the running instance and attach it as an HTTP response header (X-Instance-Port), as well as the IP address.
## Testing

Use terminal to start different instances of different services and eureka server. To start a service use this command: $env:DB_PASSWORD=password_string; $env:DB_USERNAME=username_string; .\mvnw.cmd spring-boot:run 
Start the eureka server using following command: ./mvnw spring-boot:run.

The implementation was tested through Postman.

Login:

```http
POST http://localhost:8080/api/auth/login
```

Protected request with token:

```http
GET http://localhost:8080/api/users
Authorization: Bearer <token>
```

Logout:

```http
POST http://localhost:8080/api/auth/logout
Authorization: Bearer <token>
```

After logout, the same token can no longer be used and the gateway returns:

```http
401 Unauthorized
```