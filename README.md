# Multi-Tenant Footwear Shop Management SaaS

A production-oriented Multi-Tenant Footwear Shop Management SaaS application built using **Java 21**, **Spring Boot 3**, **PostgreSQL**, **Flyway**, **Spring Security (JWT)**, **React**, **TypeScript**, and **Tailwind CSS**.

---

## Architecture Overview

- **Monolith Style**: Modular Monolith.
- **Multi-Tenancy Model**: Shared Database, Shared Schema with `tenant_id` column discrimination.
- **Access Control**: Role-Based Access Control (`ROLE_SUPER_ADMIN`, `ROLE_SHOP_OWNER`, `ROLE_STAFF`).
- **Data Integrity**: Flyway schema migrations, Hibernate strict schema validation (`ddl-auto: validate`).

---

## Tech Stack

### Backend
- **Language**: Java 21 LTS
- **Framework**: Spring Boot 3.4.x
- **Persistence**: Spring Data JPA & Hibernate 6
- **Database**: PostgreSQL 17
- **Migrations**: Flyway
- **Security**: Spring Security & JJWT (JSON Web Token)
- **Build Tool**: Maven

### Frontend
- **Framework**: React 19 + TypeScript
- **Bundler**: Vite 6
- **Styling**: Tailwind CSS & shadcn/ui components
- **HTTP Client**: Axios with Tenant and Auth Interceptors

---

## Directory Structure

```text
Footwear-Shop-Management/
├── backend/            # Spring Boot 3 Java 21 Modular Monolith
├── frontend/           # React + Vite + TypeScript Application
├── docker-compose.yml  # PostgreSQL container configuration
├── .env.example        # Environment variable template
└── README.md
```

---

## Getting Started (Phase 1 Setup)

### 1. Prerequisites
- **JDK 21**
- **Maven 3.9+** (or Maven Wrapper `mvnw`)
- **Node.js 20+** & **npm 10+**
- **PostgreSQL 15+**

### 2. Environment Setup
Copy `.env.example` to `.env` in the root (and in `backend/` and `frontend/` as needed):
```bash
cp .env.example .env
```

### 3. Database Setup
Create the PostgreSQL database (if running locally without Docker):
```sql
CREATE DATABASE footwear_saas_dev;
CREATE DATABASE footwear_saas_test;
```
Or start PostgreSQL using Docker:
```bash
docker compose up -d
```

### 4. Backend Build & Run
```bash
cd backend
./mvnw clean install
./mvnw spring-boot:run
```

### 5. Frontend Development Server
```bash
cd frontend
npm install
npm run dev
```

---

## Project Status

- **Phase 1 (Active)**: Infrastructure setup, multi-tenant database baseline, environment configs, frontend & backend initial skeletons.
- **Phase 2 (Pending Review)**: Authentication, JWT & Multi-tenant Context Resolution.

