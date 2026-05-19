## Prije pokretanja task 9, pokrenuti u MySQL:

SET FOREIGN\_KEY\_CHECKS = 0;

DROP DATABASE IF EXISTS user\_db;
DROP DATABASE IF EXISTS project\_db;
DROP DATABASE IF EXISTS billing\_db;
DROP DATABASE IF EXISTS communication\_db;

CREATE DATABASE user\_db CHARACTER SET utf8mb4 COLLATE utf8mb4\_unicode\_ci;
CREATE DATABASE project\_db CHARACTER SET utf8mb4 COLLATE utf8mb4\_unicode\_ci;
CREATE DATABASE billing\_db CHARACTER SET utf8mb4 COLLATE utf8mb4\_unicode\_ci;
CREATE DATABASE communication\_db CHARACTER SET utf8mb4 COLLATE utf8mb4\_unicode\_ci;

SET FOREIGN\_KEY\_CHECKS = 1;



1. U sljedećim mikroservisima potrebno je dodati environment varijable za DB\_USERNAME i DB\_PASSWORD: user-service, project-service, billing-service, communication-service





## RSA ključevi (lokalna konfiguracija)



Za lokalni razvoj potrebno je ručno generisati RSA key pair i spremiti ga u lokalni folder (nije dio Git repozitorija).



##### 1\) Kreiranje foldera za ključeve



mkdir -p /path/to/project/keys

cd /path/to/project/keys



##### 2\) Generisanje private key (RSA 2048)



openssl genrsa -out private\_key.pem 2048



##### 3\) Konverzija private key u PKCS8 format



openssl pkcs8 -topk8 -inform PEM -outform PEM -nocrypt \\

&#x20; -in private\_key.pem \\

&#x20; -out private\_key\_pkcs8.pem



##### 4\) Generisanje public key iz private key (PKCS8)



openssl rsa -in private\_key\_pkcs8.pem -pubout -out public\_key\_pkcs8.pem



Nakon ovoga folder keys/ treba sadržavati:



private\_key\_pkcs8.pem

public\_key\_pkcs8.pem



##### Environment varijable

##### API Gateway (public key path)



U api-gateway potrebno je postaviti environment varijablu:



JWT\_PUBLIC\_KEY\_PATH=file:/path/to/project/keys/public\_key\_pkcs8.pem



##### User Service (private key path)



U user-service potrebno je postaviti environment varijablu:



JWT\_PRIVATE\_KEY\_PATH=file:/path/to/project/keys/private\_key\_pkcs8.pem



## DOCKER COMPOSE ZA RABBITMQ:



Prije nego što se pokrenu mikroservisi potrebno je pokrenuti dokcer kontejner koristeći sljedeću komandu u korijenskom folderu projekta: docker compose up -d 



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

