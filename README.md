# QR Ticket — Backend API

RESTful backend service for **QR Ticket**, an event management, ticket booking, and QR code check-in platform built with **Spring Boot**, **Spring Security (JWT)**, and **MySQL**.

> **Frontend Repository:** [NTQuyeen/qr_ticket_fe](https://github.com/NTQuyeen/qr_ticket_fe)

---

## Overview

QR Ticket allows event organizers to create and publish events, participants to browse events and book digital QR tickets, organizers to scan QR codes at the gate for real-time check-in, and administrators to oversee the entire platform.

### Key Features by Role

- **Public (Unauthenticated)**
  - Register and log in with JWT-based authentication
  - Browse published events, filter by category, view event details and available ticket types
- **Participant (`ROLE_PARTICIPANT`)**
  - Book tickets and view booking history
  - Cancel bookings
  - Retrieve issued digital tickets with unique QR payloads
  - Save and manage favorite events
  - Update profile and change password
- **Organizer (`ROLE_ORGANIZER`)**
  - Create, update, publish, and cancel events
  - Create, update, and manage ticket types (pricing, quota)
  - Scan and validate QR tickets for event check-in
  - View check-in history, attendee list, and event statistics
- **Admin (`ROLE_ADMIN`)**
  - View platform-wide dashboard metrics
  - Manage event categories
  - Manage organizer and participant accounts
  - Moderate and manage events across the platform

---

## Tech Stack

- **Language:** Java 21
- **Framework:** Spring Boot 4.0.8 (Web MVC, Data JPA, Security, Validation)
- **Authentication:** Stateless JWT (`jjwt` 0.12.6) + BCrypt password hashing
- **Database:** MySQL (`mysql-connector-j`)
- **API Documentation:** OpenAPI 3 / Swagger UI (`springdoc-openapi-starter-webmvc-ui` 3.1.0)
- **Build Tool:** Maven (with Maven Wrapper `mvnw` / `mvnw.cmd`)

---

## Project Structure

```text
src/main/java/com/example/qrticket/
├── config/         # Security, CORS, OpenAPI, and initial admin seeding
├── controller/     # REST controllers (Public, Auth, Participant, Organizer, Admin)
├── dto/            # Request and response Data Transfer Objects
├── entity/         # JPA entities and enums (User, Event, Ticket, Booking, CheckIn, ...)
├── exception/      # Custom exceptions and GlobalExceptionHandler
├── repository/     # Spring Data JPA repositories
├── security/       # JWT authentication filter
└── service/        # Business logic layer
```

---

## API Overview

| Prefix | Access | Description |
| :--- | :--- | :--- |
| `/api/auth/**` | Public | User registration and login (returns JWT) |
| `/api/events/**`, `/api/categories/**` | Public (`GET`) | Browse events, ticket types, and categories |
| `/api/bookings/**`, `/api/tickets/**`, `/api/favorites/**` | `PARTICIPANT` | Ticket booking, QR tickets, and favorites |
| `/api/organizer/**` | `ORGANIZER` | Event/ticket management, QR check-in, attendees & stats |
| `/api/admin/**` | `ADMIN` | Dashboard, categories, organizers, participants & events |
| `/api/profile/**` | Authenticated | Profile details and password management |

Interactive API documentation is available via Swagger UI once the server is running:
- **Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **OpenAPI JSON:** `http://localhost:8080/v3/api-docs`

---

## Getting Started

### Prerequisites

- **JDK 21** or higher
- **MySQL 8+**

### 1. Clone the repository

```bash
git clone https://github.com/NTQuyeen/qr_ticket_be.git
cd qr_ticket_be
```

### 2. Configure the database & environment

1. Create a MySQL database named `qr_ticket`:
   ```sql
   CREATE DATABASE qr_ticket CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```
2. Update `src/main/resources/application.properties` with your local MySQL credentials and a strong JWT secret:
   ```properties
   spring.datasource.url=jdbc:mysql://localhost:3306/qr_ticket?useSSL=false&serverTimezone=Asia/Ho_Chi_Minh&allowPublicKeyRetrieval=true
   spring.datasource.username=your_db_username
   spring.datasource.password=your_db_password

   # Note: Change to "update" on first run if tables have not been created yet
   spring.jpa.hibernate.ddl-auto=validate

   jwt.secret=your-strong-secret-key
   jwt.expiration=86400000
   ```
   > **Security Note:** Never commit real production database passwords or JWT secrets to version control. Use environment variables or an ignored local profile in production.

### 3. Run the application

- **Windows (PowerShell / CMD):**
  ```powershell
  .\mvnw.cmd spring-boot:run
  ```
- **macOS / Linux:**
  ```bash
  ./mvnw spring-boot:run
  ```

The server starts on `http://localhost:8080`. On first startup, `DataInitializer` automatically seeds an initial `ADMIN` account using the `admin.seed.*` properties if it does not already exist.

### 4. Run tests

```bash
./mvnw test
```
