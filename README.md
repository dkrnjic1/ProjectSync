# ProjectSync

ProjectSync is a microservices-based system for managing projects, tasks, time tracking, and billing.

## Services

- user-service → users and roles
- project-service → projects and tasks
- billing-service → invoices and time tracking
- communication-service → comments and notifications

## Tech Stack

- Java
- Spring Boot
- Spring Data JPA
- MySQL

## Setup

1. Create databases:
   user_db
   project_db
   billing_db
   communication_db

2. Set environment variables:
   DB_USERNAME=your_username
   DB_PASSWORD=your_password

3. Run each service separately

## Ports

- 8081 → user-service  
- 8082 → project-service  
- 8083 → billing-service  
- 8084 → communication-service

---

Each service has its own database and runs independently.
