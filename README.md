# SmartRecover – AI-Powered Lost and Found Management System

An intelligent, AI-powered lost and found management platform designed to simplify item recovery within campus communities.

SmartRecover helps students and administrators report lost and found belongings, discover potential matches using AI, verify ownership through a hybrid verification process, and manage recovery requests through a centralized platform.

<p align="center">

**AI-Powered | Campus-Focused | Secure | Intelligent**

</p>

---

## Live Demo

- **Live Application:** https://smartrecover-app-sineka.onrender.com
- **GitHub Repository:** https://github.com/sineka28/SmartRecover-AI-Powered-Lost-and-Found-Management-System-for-Campus-Communities

---

## Project Overview

Losing personal belongings in a college or university campus can be stressful. Traditional lost-and-found processes often depend on manual reporting, notice boards, or contacting multiple departments.

SmartRecover addresses this problem by providing a centralized web platform with AI-assisted image analysis, intelligent item matching, and secure claim verification.

The platform connects students and administrators to make the recovery process more organized, transparent, and efficient.

## Key Features

### 1. User Authentication and Management
- Secure user registration and login.
- JWT-based authentication.
- Password encryption using BCrypt.
- Role-based access for students and administrators.
- User profile management.

### 2. Lost and Found Reporting
- Report lost and found belongings.
- Upload item images.
- Provide item descriptions, categories, and locations.
- Browse and search reported items.

### 3. AI Vision Agent
- AI-assisted image analysis using Google Gemini.
- Extracts relevant item information from uploaded images.
- Helps populate item reporting forms.
- Supports image validation and analysis.

### 4. AI-Powered Item Matching
- Identifies potential matches between lost and found reports.
- Uses item information and similarity analysis.
- Provides explainable matching results to assist users.

### 5. Hybrid Claim Verification
- Allows users to submit ownership claims.
- Combines submitted proof information with verification workflows.
- Supports administrator approval, rejection, and requests for additional information.

### 6. AI Agent Management
- AI-assisted processing for supported platform workflows.
- Execution tracking and response information.
- Persistent AI execution history.

### 7. Search and Pagination
- Search and filter reported items.
- Server-side pagination for supported search operations.
- Structured page-based results.

### 8. Password Recovery
- Forgot-password and password-reset workflows.
- Secure reset-token handling.
- Token expiry and validation.
- Email delivery integration.

### 9. Admin Dashboard
- Centralized administration.
- Manage users, reported items, and claims.
- Review ownership verification requests.
- Monitor platform activity.

### 10. Notifications
- Notifications for relevant platform activities.
- Updates regarding claim status and recovery workflows.

---

## Technology Stack

| Layer | Technologies |
|---|---|
| Frontend | React.js, JavaScript, CSS |
| Backend | Java, Spring Boot |
| Database | PostgreSQL |
| ORM | Spring Data JPA, Hibernate |
| Authentication | Spring Security, JWT |
| Password Security | BCrypt |
| AI Integration | Google Gemini API |
| API Communication | REST APIs |
| Build Tool | Maven |
| Deployment | Render |
| Version Control | Git, GitHub |

---

## System Architecture

```text
             STUDENT / ADMIN
                    |
                    v
             REACT FRONTEND
                    |
                    v
             REST API LAYER
                    |
                    v
           SPRING BOOT BACKEND
                    |
       +------------+------------+
       |            |            |
       v            v            v
  AUTHENTICATION  AI AGENTS   ITEM & CLAIM
                              MANAGEMENT
       |            |            |
       +------------+------------+
                    |
                    v
               POSTGRESQL
```

Google Gemini API is integrated for supported AI-powered operations.

---

## Application Modules

| Module | Description |
|---|---|
| Authentication | Registration, login, and secure access |
| Dashboard | Overview of platform activities |
| Lost Items | Report and manage lost belongings |
| Found Items | Report and manage found belongings |
| AI Matches | View potential lost-and-found matches |
| My Claims | Track ownership verification requests |
| Notifications | Receive activity updates |
| AI Agents | Access supported AI-powered workflows |
| Search | Search and filter reported items |
| Profile | Manage user information |
| Admin Dashboard | Administrative management |

---

## Local Installation and Setup

### Prerequisites

Make sure the following tools are installed:

- Java 17 or later
- Node.js and npm
- PostgreSQL
- Git

### 1. Clone the Repository

```bash
git clone https://github.com/sineka28/SmartRecover-AI-Powered-Lost-and-Found-Management-System-for-Campus-Communities.git
```

### 2. Navigate to the Project

```bash
cd SmartRecover-AI-Powered-Lost-and-Found-Management-System-for-Campus-Communities
```

### 3. Configure PostgreSQL

Create a PostgreSQL database named:

```sql
CREATE DATABASE smartrecover;
```

Configure the required environment variables in your backend terminal:

```powershell
$env:DATABASE_URL="jdbc:postgresql://localhost:5432/smartrecover"
$env:JWT_SECRET="YOUR_SECURE_JWT_SECRET"
$env:PORT="8080"
```

For AI-powered image analysis, configure:

```powershell
$env:GEMINI_API_KEY="YOUR_GEMINI_API_KEY"
```

For password-reset email delivery, configure the required email provider credentials:

```powershell
$env:RESEND_API_KEY="YOUR_RESEND_API_KEY"
$env:MAIL_FROM="YOUR_VERIFIED_SENDER_EMAIL"
```

**Security:** Never commit API keys, database passwords, JWT secrets, or other credentials to GitHub.

### 4. Start the Backend

```powershell
.\mvnw.cmd spring-boot:run
```

Backend:

```text
http://localhost:8080
```

### 5. Start the Frontend

Open another terminal and navigate to the frontend directory:

```bash
cd frontend
npm install
npm start
```

Frontend:

```text
http://localhost:3000
```

---

## Security and Privacy

SmartRecover incorporates security measures including:

- JWT-based authentication.
- BCrypt password hashing.
- Role-based access control.
- Secure password-reset token handling.
- Backend validation of user requests.
- Controlled ownership verification workflows.

Users should avoid sharing sensitive personal information in item descriptions or uploaded images.

---

## Testing

The project includes backend and frontend automated tests.

Backend:

```powershell
.\mvnw.cmd test
```

Frontend:

```bash
npm test
```

Frontend production build:

```bash
npm run build
```

---

## Deployment

The application is deployed using Render.

**Live URL:** https://smartrecover-app-sineka.onrender.com

Deployment configuration uses environment variables for sensitive credentials and external service integrations.

---

## Future Enhancements

- Improved AI-based visual recognition.
- Enhanced matching accuracy.
- Real-time notifications.
- Advanced analytics for administrators.
- Improved accessibility and responsive design.
- Additional verification mechanisms for item ownership.

---

## Project Information

| Field | Details |
|---|---|
| Project Name | SmartRecover |
| Project Type | AI-Powered Web Application |
| Domain | Artificial Intelligence and Web Development |
| Target Users | Students and Campus Administrators |
| Development Approach | Individual Academic Project |
| Repository | GitHub |
| Deployment | Render |

---

## Author

**SINEKA K**

B.Tech – Artificial Intelligence and Data Science

GitHub: https://github.com/sineka28

---

## License

This project is developed for academic and educational purposes. Please contact the author before redistributing or reusing the project commercially.

---

<p align="center">

**SmartRecover – Making Lost Things Found Again.**

</p>
