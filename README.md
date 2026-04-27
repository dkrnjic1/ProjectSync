# User Service – Extended Features

This microservice manages users and roles within the system. In addition to basic CRUD operations, it has been extended with several advanced features:

Pagination and sorting of users
Search users by name or email
Filter users by active status and role
Batch creation of multiple users
Transactional deactivation of users by role

All endpoints are exposed via REST API and tested using Postman. The service follows a layered architecture (Controller → Service → Repository → Database) and uses DTOs for data transfer and proper exception handling for error cases.