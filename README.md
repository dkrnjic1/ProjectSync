# Microservices Setup

This branch contains the initial microservices structure of the system.

## What is included

- 4 independent services:
  - user-service
  - project-service
  - billing-service
  - communication-service

- JPA entities for each service
- Database schemas per service
- Initial data loaded on startup

## Notes

- Services are not directly connected via database relations
- Communication between services is based on IDs
- Each service uses its own database

## Run

1. Create databases
2. Set DB_USERNAME and DB_PASSWORD
3. Start services

Everything should run independently.
