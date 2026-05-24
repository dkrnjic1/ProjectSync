# ProjectSync - Aplikacija za Upravljanje Projektima

## Opis projekta

ProjectSync je mikroservisna aplikacija za upravljanje projektima, taskovima, vremenskim prijavama, fakturama i komunikacijom između članova tima.

Aplikacija omogućava različitim ulogama (`ADMIN`, `LEAD`, `DEVELOPER`, `CLIENT`) da rade sa projektima na način koji odgovara njihovim ovlaštenjima.

---

# Mikroservisna arhitektura

Aplikacija se sastoji od:

- 6 mikroservisa
- API Gateway-a
- Eureka Server-a
- React frontend aplikacije

## 1. Eureka Server (`port 8761`)

- Service discovery — centralna registracija svih servisa
- Omogućava servisima da se pronađu bez poznavanja IP adresa

## 2. API Gateway (`port 8080`)

- Jedinstvena ulazna tačka za sve zahtjeve
- Provjerava JWT tokene i prosljeđuje zahtjeve odgovarajućim servisima
- Dodaje korisničke podatke u header-e:
  - `X-User-Id`
  - `X-User-Role`
  - `X-User-Email`

## 3. User Service (`port 8081`)

- Upravljanje korisnicima (CRUD operacije)
- Upravljanje rolama:
  - `ADMIN`
  - `LEAD`
  - `DEVELOPER`
  - `CLIENT`
- JWT token generisanje i validacija
- Blacklist tokena (odjavljeni tokeni)

## 4. Project Service (`port 8082`)

- Upravljanje projektima
- Upravljanje taskovima
- Task dependencies (zavisnosti između taskova)
- Računanje napretka projekta na osnovu završenih taskova
- RabbitMQ event publishing za task assignment

## 5. Billing Service (`port 8083`)

- Upravljanje fakturama (invoices)
- Upravljanje vremenskim prijavama (time entries)
- Automatsko računanje ukupnih sati i iznosa na fakturi
- Statusi faktura:
  - `SENT`
  - `VIEWED`
  - `PARTIALLY_PAID`
  - `PAID`
  - `OVERDUE`
  - `CANCELLED`

## 6. Communication Service (`port 8084`)

- Upravljanje notifikacijama za korisnike
- Upravljanje komentarima na projekte
- RabbitMQ consumer za task assignment notifikacije

## 7. Frontend (React) (`port 3000`)

- Korisnički interfejs za sve funkcionalnosti
- Dashboard sa pregledom projekata, taskova i notifikacija
- Stranice:
  - Projekti
  - Taskovi
  - Notifikacije
  - Fakture

---

# Tehnologije

## Backend

- Java 17
- Spring Boot 4.0.5
- Spring Cloud (Eureka, OpenFeign, Gateway)
- Spring Security
- Spring Data JPA
- MySQL 8
- RabbitMQ
- Maven
- JWT autentifikacija (RSA ključevi)

## Frontend

- React 19
- React Router DOM 7
- Vite
- Nginx (za serviranje statičkih fajlova)

---

# Uloge korisnika i permisije

## ADMIN

- Pristup svim projektima, taskovima i fakturama
- Upravljanje korisnicima i rolama
- Brisanje bilo čega
- Bulk operacije

## LEAD (Voditelj projekta)

- Vidi samo projekte koje vodi
- Može kreirati/urediti/brisati taskove na svojim projektima
- Može kreirati fakture za svoje projekte
- Ne može mijenjati time entries
- Može vidjeti komentare na svojim projektima

## DEVELOPER (Programer)

- Vidi projekte na kojima ima dodijeljene taskove
- Vidi samo svoje taskove
- Može mijenjati status svojih taskova
- Može dodavati time entries
- Može dodavati komentare na projekte
- Ne može kreirati fakture

## CLIENT (Klijent)

- Vidi samo svoj projekat
- Vidi fakture za svoj projekat
- Može mijenjati status fakture (`PAID`, `CANCELLED`)
- Ne vidi taskove i komentare

---

# RabbitMQ - Event Driven komunikacija

Kada `LEAD` kreira task i dodijeli ga `DEVELOPER`-u:

1. `Project Service` objavljuje `TASK_ASSIGNED` event
2. `Communication Service` sluša event
3. `Communication Service` kreira notifikaciju za developer-a
4. `Communication Service` objavljuje:
   - `NOTIFICATION_SUCCESS`
   - ili `NOTIFICATION_FAILED`
5. `Project Service` po uspjehu mijenja status taska u `ASSIGNED`

---

# Baze podataka

Svaki servis ima svoju bazu podataka:

| Servis | Baza |
|---|---|
| User Service | `user_db` |
| Project Service | `project_db` |
| Billing Service | `billing_db` |
| Communication Service | `communication_db` |

---

# Razmjena podataka između servisa

## Feign Clienti

Sinkrona komunikacija preko HTTP-a.

Primjer:

```text
Billing Service -> Project Service
```

## RabbitMQ

Asinhrona komunikacija između servisa.

Primjer:

```text
Project Service -> Communication Service
```

## API Gateway

- Prosljeđuje korisničke header-e svim servisima

---

# Pokretanje u Docker-u

Svi servisi su dockerizovani i pokreću se jednom komandom:

```bash
docker-compose up -d --build
```

Kompletan postupak pokretanja opisan je ispod.

---

# Demo podaci

Pri prvom pokretanju, `DataInitializer` klase popunjavaju baze sa demo podacima:

- Korisnici
- Projekti
- Taskovi
- Task dependencies
- Fakture
- Komentari
- Notifikacije

---

# Glavne funkcionalnosti

1. Autentifikacija i autorizacija (JWT)
2. Upravljanje projektima (CRUD)
3. Upravljanje taskovima sa zavisnostima
4. Praćenje napretka projekta
5. Vremenske prijave za taskove
6. Generisanje faktura
7. Notifikacije pri dodjeli taskova
8. Komentari na projektima
9. Role-based prikaz podataka

---

# Primjeri API ruta

| Metoda | Ruta | Opis |
|---|---|---|
| `GET` | `/api/projects` | Lista projekata |
| `POST` | `/api/projects` | Kreiranje projekta |
| `GET` | `/api/tasks` | Lista taskova |
| `PATCH` | `/api/tasks/{id}/status` | Promjena statusa taska |
| `GET` | `/api/invoices` | Lista faktura |
| `POST` | `/api/invoices` | Kreiranje fakture |
| `PATCH` | `/api/invoices/{id}/status` | Promjena statusa fakture |
| `GET` | `/api/notifications/user/{userId}` | Notifikacije korisnika |
| `POST` | `/api/comments` | Dodavanje komentara |

---

# Cilj projekta

ProjectSync demonstrira:

- Mikroservisnu arhitekturu sa Spring Boot-om
- Service discovery (Eureka)
- API Gateway pattern
- JWT autentifikaciju sa RSA ključevima
- Event-driven komunikaciju (RabbitMQ)
- Dockerizaciju i orchestration (Docker Compose)
- Razdvajanje baza podataka po servisima
- Role-based access control (RBAC)

---

# Docker pokretanje projekta

## Preduslovi

1. Instalirati Docker Desktop
2. Pokrenuti Docker Desktop i sačekati status `Running`
3. Preporučeno minimum 8GB RAM-a

---

# Struktura projekta

```text
projectsync/
├── docker/
│   └── config/
│       ├── private_key_pkcs8.pem
│       └── public_key_pkcs8.pem
├── api-gateway/
├── user-service/
├── project-service/
├── billing-service/
├── communication-service/
├── eureka/
├── nwt-ui/
├── .env
└── docker-compose.yml
```

---

# Korak 1 — Kreiranje `.env` fajla

U root folderu kreirati `.env` fajl:

```env
MYSQL_ROOT_PASSWORD=rootpassword
DB_USERNAME=project_user
DB_PASSWORD=project_pass
JWT_PUBLIC_KEY_PATH=/app/config/public_key_pkcs8.pem
JWT_PRIVATE_KEY_PATH=/app/config/private_key_pkcs8.pem
```

---

# Korak 2 — Postavljanje JWT ključeva

Kreirati folder:

```text
docker/config
```

Kopirati fajlove:

- `private_key_pkcs8.pem`
- `public_key_pkcs8.pem`

u folder:

```text
docker/config/
```

> Ključevi moraju biti u PKCS#8 formatu.

---

# Korak 3 — Čišćenje projekta

```bash
docker-compose down -v
docker system prune -a
```

---

# Korak 4 — Pokretanje

```bash
docker-compose up -d --build
```

---

# Korak 5 — Praćenje logova

```bash
docker-compose logs -f
```

---

# Korak 6 — Provjera da li sve radi

Otvoriti u browseru:

- `http://localhost:8761` — Eureka Dashboard
- `http://localhost:3000` — Frontend aplikacija

---

# Demo korisnici

| Uloga | Email | Password |
|---|---|---|
| ADMIN | `amina@projectsync.ba` | `admin123` |
| LEAD | `lejla@projectsync.ba` | `lejla123` |
| DEVELOPER | `haris@projectsync.ba` | `haris123` |
| CLIENT | `alfa@client.ba` | `alfa123` |

---

# Korisne Docker komande

## Zaustavi sve

```bash
docker-compose down
```

## Zaustavi i obriši baze

```bash
docker-compose down -v
```

## Pogledaj status

```bash
docker-compose ps
```

## Logovi jednog servisa

```bash
docker-compose logs -f user-service
```

## Restart jednog servisa

```bash
docker-compose restart user-service
```

## Ulazak u shell kontejnera

```bash
docker-compose exec user-service sh
```

## Rebuild jednog servisa

```bash
docker-compose build --no-cache api-gateway
```

---

# Napomene

- Prvo pokretanje može trajati 2–3 minute
- Eureka-u treba oko 40 sekundi da se pokrene
- API Gateway-u treba oko 30 sekundi da se inicijalizuje
- Ako neki servis ne radi, provjeriti logove:

```bash
docker-compose logs [naziv-servisa]
```