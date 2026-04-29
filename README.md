# User Service – Extended Features

This microservice manages users and roles within the system. In addition to basic CRUD operations, it has been extended with several advanced features:

Pagination and sorting of users
Search users by name or email
Filter users by active status and role
Batch creation of multiple users
Transactional deactivation of users by role

All endpoints are exposed via REST API and tested using Postman. The service follows a layered architecture (Controller → Service → Repository → Database) and uses DTOs for data transfer and proper exception handling for error cases.

# Eureka server - load balancing test and configuration

In task 4-5 we have demonstrated client-side load balancing in a microservices architecture using Spring Cloud. The system consists of multiple instances of a user-service, a communication-service that acts as a client, and a Eureka Server used for service discovery. The goal is to verify that incoming requests are distributed across multiple service instances and to measure the distribution.
The system contains the following components:

Eureka Server (Service Registry)
user-service (2 running instances)
communication-service 

All services register with Eureka using their service name (user-service) instead of fixed IP addresses or ports.
Since both service instances return identical responses, it was not possible to determine which instance handled each request.
To solve this, a custom HTTP filter was introduced in the user-service.
A custom Servlet Filter was implemented inside each user-service instance to intercept every incoming request, retrieve the port of the running instance and attach it as an HTTP response header (X-Instance-Port).

To configure the system, start two instances of user-service using terminal and next commands for instance1 and instance2 of the user-service respectully:
$env:SERVER_PORT=8081; ./mvnw spring-boot:run and $env:SERVER_PORT=8085; ./mvnw spring-boot:run. Start the eureka server using following command: ./mvnw spring-boot:run. Start the communication service via intellij environment.