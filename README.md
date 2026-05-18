## Prije pokretanja task 9, pokrenuti u MySQL:

SET FOREIGN_KEY_CHECKS = 0;

DROP DATABASE IF EXISTS user_db;
DROP DATABASE IF EXISTS project_db;
DROP DATABASE IF EXISTS billing_db;
DROP DATABASE IF EXISTS communication_db;

CREATE DATABASE user_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE project_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE billing_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE communication_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

SET FOREIGN_KEY_CHECKS = 1;

## Nakon toga pokrenuti redom:

1. MySQL mora biti upaljen
2. Eureka/discovery service
3. user-service
4. project-service
5. billing-service
6. communication-service
7. api-gateway
8. frontend

Redoslijed je bitan jer seed koristi iste ID-jeve kroz servise