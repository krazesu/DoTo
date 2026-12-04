# DoTo
 
![Java](https://img.shields.io/badge/Java-21%2B-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-336791)
![Status](https://img.shields.io/badge/status-in%20development-yellow)

**DoTo** is a collaboration web app where users work together on projects. Teams create workspaces, assign and track tasks, discuss them in comments, and see every change appear live on their teammates' screens.
 
This repository currently contains the **backend**: a REST API with real-time updates over WebSocket, built with Java and Spring Boot.
 
> **Status:** under active development. The backend features below are implemented and tested.

 ## Summary
 
Group projects often fall apart over unclear ownership and unseen progress. DoTo gives each team a **workspace** with a shared task board:
 
- Anyone can create a workspace and invite other users with a short invite code.
- Members create tasks, assign them, move them from *To Do* to *Done*, and break them into subtasks.
- Progress is calculated automatically, for each task and for the whole workspace.
- Every change is pushed instantly to everyone in the workspace, so there is no refreshing and no stale board.

## Features
 
### Accounts and security
- Registration and login with username and password (BCrypt hashing)
- Stateless authentication with JWT access tokens
- Role-based access in every workspace: **Owner**, **Admin**, **Member**
 
### Workspaces
- Create, rename, and delete workspaces
- Join with an 8-character invite code (hidden from regular members)
- Manage members: promote to admin, remove, or leave
 
### Tasks
- Title, description, priority (`LOW`, `MEDIUM`, `HIGH`, `URGENT`), due date, and one assignee
- Status flow: `TODO` → `IN_PROGRESS` → `IN_REVIEW` → `DONE` (tasks can be reopened)
- Subtasks as a checklist that drives task progress
- Filtering by status, priority, assignee, and due date, with pagination
- Overdue flag on unfinished tasks
- Optimistic locking: if two people edit the same task, the second save gets a `409` instead of silently overwriting the first
 
### Progress and activity
- Workspace summary: counts per status, completion percentage, overdue and unassigned tasks, and assigned versus done for each member
- Activity feed that records who did what
 
### Real-time
- Task, subtask, comment, attachment, membership, and progress changes are pushed to every member of the workspace over WebSocket (STOMP)
 
## Tech stack
 
| Area | Technology |
|---|---|
| Language | Java 21+ |
| Framework | Spring Boot 4.1 (Spring Web MVC, Spring Data JPA, Spring Security, Spring WebSocket, Validation) |
| Database | PostgreSQL 16 |
| Migrations | Flyway |
| Authentication | JWT |
| Real-time | STOMP over WebSocket (built-in broker) |
| Build | Maven |
| Local environment | Docker Compose |
| Testing | Postman, JUnit 5, Mockito |
| Other | Lombok |
