# CP Submission Monitor - Java Spring Boot Backend

This directory contains the migrated **CP Submission Monitor** backend, written in **Java Spring Boot**. It replicates 100% of the Node.js Express backend functionality, database schemas, cookies, real-time Server-Sent Events (SSE), and Codeforces OpenID Connect integration, while delivering enterprise-grade architecture.

---

## Why Spring Boot is Better than Node.js: A Detailed Comparison

When migrating from Node.js (Express) to Java (Spring Boot), several architectural, performance, and maintenance advantages are unlocked:

### 1. Robust Type Safety & Compiler Guarantees
* **Node.js (Javascript)** is dynamically typed. Type mismatches, misspelled properties, or structural failures in request payloads (e.g., in Codeforces API payloads or Mongo DB indexes) are only caught at **runtime**.
* **Spring Boot (Java)** uses static typing. The Java compiler verifies all variable types, class structures, and database mapping definitions during compilation. This prevents entire categories of production bugs before the server is even deployed.

### 2. True Multithreading vs. Single-Thread Event Loop
* **Node.js** runs on a single thread. When performing CPU-intensive tasks—such as `buildSnapshots()` which aggregates cumulative submissions and rating history over 365 days—Node.js **blocks the entire event loop**. While one user’s analytics sync is running, *all other incoming requests are paused*.
* **Spring Boot** handles requests using a thread pool. CPU-intensive operations run in parallel on separate threads, and the real-time `/api/codeforces/monitor` Server-Sent Events (SSE) connections run asynchronously on scheduler pools without blocking other users or resource threads.

### 3. Dependency Injection & Architecture Standards
* **Express** is a micro-framework, leading to ad-hoc project structures where developers must manually decide how to stitch together controllers, services, database models, and routes.
* **Spring Boot** enforces the industry-standard **MVC / Layered Architecture** (Controllers -> Services -> Repositories -> Models) out of the box using **Dependency Injection (IoC)**. This structural discipline keeps the codebase organized, testable, and highly readable as it scales.

### 4. Built-in Security and Standardized Authentication
* In the Node.js codebase, authentication required manual middleware wiring (`protect` and `protectCodeforces`), token parsing, cookie operations, and hand-written error handlers.
* **Spring Security** provides a mature, standardized filtering pipeline. It intercepts requests, validates security context, manages session state, handles CORS headers, and handles HTTP response security globally.

### 5. Standardized Data Layer (Spring Data MongoDB)
* In Node.js, Mongoose handles database access. In Spring Boot, **Spring Data MongoDB** is used. It provides powerful query abstractions (`MongoRepository`), easy index control (configured in `MongoConfig`), and simple programmatic operations like `BulkOperations` for bulk updates.

---

## Tech Stack

* **Java 17** (LTS)
* **Spring Boot 3.3.0** (Spring Web, Spring Security, Spring Data MongoDB, Spring Webflux)
* **JJWT (io.jsonwebtoken)** for JWT parsing and generation.
* **MongoDB** (Shared with the frontend/Node.js backend)

---

## Quick Start Guide (Windows)

Since Java and Maven might not be installed on your Windows machine, follow these simple steps to configure your environment and run the backend:

### Step 1: Install Java 17 and Maven
Open your **PowerShell** or **Command Prompt** as Administrator and run the following command using the Windows Package Manager (`winget`):

```powershell
# Install Microsoft OpenJDK 17
winget install Microsoft.OpenJDK.17

# Install Apache Maven
winget install Apache.Maven
```

*Note: Restart your terminal after installation so the paths are updated.*

### Step 2: Configure Environment Variables
Create a `.env` file in this directory (or use the one in the parent `Backend` folder). Spring Boot will read environment values automatically.

Required configurations:
```properties
PORT=3000
MONGO_URI=mongodb://127.0.0.1:27017/cp_submission_monitor
JWT_SECRET=replace-with-a-long-random-secret-at-least-256-bits-long
CLIENT_URL=http://localhost:5173
CLIENT_ID=your-codeforces-oauth-client-id
CLIENT_SECRET=your-codeforces-oauth-client-secret
CF_REDIRECT_URI=http://localhost:3000/api/auth/callback
CF_ISSUER=https://codeforces.com
CROSS_SITE_COOKIES=false
```

### Step 3: Run the Application
From the `JavaBackend` directory, compile and run the application:

```powershell
# Run the application using Maven
mvn spring-boot:run
```

The application will start on port `3000` (or the port defined in your `.env` file) and connect to your MongoDB database.

### Step 4: Build a Production Package
To build a standalone executable `.jar` file:

```powershell
mvn clean package -DskipTests
```
The output jar will be created in the `target/` directory and can be run anywhere with `java -jar target/monitor-1.0.0.jar`.
