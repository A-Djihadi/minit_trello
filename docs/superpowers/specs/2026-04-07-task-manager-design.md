# Task Manager API — Design Spec
**Date:** 2026-04-07
**Stack:** Java 21 · Spring Boot 3.3 · Spring Data JPA · Spring Security · PostgreSQL · Maven

---

## 1. Objectif

API REST de gestion de tâches (mini-Trello simplifié), conçue pour servir de base à des exercices DevOps : containerisation, CI/CD, Kubernetes, Helm, IaC, observabilité.

Le code applicatif reste volontairement simple pour que le focus soit sur les pratiques DevOps.

---

## 2. Architecture

**Pattern choisi : Layered architecture avec DTOs explicites (Controller → Service → Repository)**

L'entité JPA `Task` ne sort jamais du service — les échanges HTTP passent par des DTOs dédiés (`TaskRequest` / `TaskResponse`).

```
minit_trello/
├── src/main/java/com/devops/taskmanager/
│   ├── TaskManagerApplication.java
│   ├── config/
│   │   └── SecurityConfig.java
│   ├── controller/
│   │   └── TaskController.java
│   ├── dto/
│   │   ├── TaskRequest.java
│   │   └── TaskResponse.java
│   ├── model/
│   │   ├── Task.java
│   │   └── TaskStatus.java
│   ├── repository/
│   │   └── TaskRepository.java
│   └── service/
│       └── TaskService.java
├── src/main/resources/
│   └── application.yml
├── src/test/java/.../
│   └── TaskControllerTest.java
├── Dockerfile
├── docker-compose.yml
└── pom.xml
```

---

## 3. Modèle de données

### Entité `Task`

| Champ         | Type          | Contraintes                  |
|---------------|---------------|------------------------------|
| `id`          | UUID          | PK, généré automatiquement   |
| `title`       | String        | NOT NULL, max 255 chars      |
| `description` | String        | nullable                     |
| `status`      | TaskStatus    | NOT NULL, défaut `TODO`      |
| `createdAt`   | LocalDateTime | auto, non modifiable         |
| `updatedAt`   | LocalDateTime | auto, mis à jour à chaque save |

### Enum `TaskStatus`
```
TODO | IN_PROGRESS | DONE
```

---

## 4. API REST

Base URL : `/api/tasks`
Authentification : **HTTP Basic Auth** sur tous les endpoints (sauf `/actuator/health`)

| Méthode  | URL                      | Description              |
|----------|--------------------------|--------------------------|
| `GET`    | `/api/tasks`             | Lister toutes les tâches |
| `GET`    | `/api/tasks?status=TODO` | Filtrer par statut       |
| `GET`    | `/api/tasks/{id}`        | Récupérer une tâche      |
| `POST`   | `/api/tasks`             | Créer une tâche          |
| `PUT`    | `/api/tasks/{id}`        | Modifier une tâche       |
| `DELETE` | `/api/tasks/{id}`        | Supprimer une tâche      |

### Exemple — `POST /api/tasks`
**Request body:**
```json
{
  "title": "Configurer le pipeline CI",
  "description": "GitHub Actions avec build Maven + push Docker",
  "status": "TODO"
}
```
**Response `201 Created`:**
```json
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "title": "Configurer le pipeline CI",
  "description": "GitHub Actions avec build Maven + push Docker",
  "status": "TODO",
  "createdAt": "2026-04-07T19:00:00",
  "updatedAt": "2026-04-07T19:00:00"
}
```

---

## 5. Authentification

- **Mécanisme :** Spring Security Basic Auth
- **Credentials par défaut :** `admin` / `admin123`
- **En production :** injectés via variables d'environnement (`APP_USERNAME`, `APP_PASSWORD`)
- **Endpoint public :** `/actuator/health` (utile pour les liveness/readiness probes Kubernetes)

---

## 6. Gestion d'erreurs

Un `@RestControllerAdvice` centralisé retourne des réponses JSON cohérentes :

| Code | Cas |
|------|-----|
| `400` | Validation échouée (title vide, status invalide) |
| `401` | Non authentifié |
| `404` | Tâche introuvable |

**Format d'erreur :**
```json
{ "status": 404, "message": "Task not found: <id>" }
```

---

## 7. Tests

- **Framework :** `@SpringBootTest` + `MockMvc`
- **DB de test :** H2 en mémoire (pas de dépendance PostgreSQL en CI)
- **Cas couverts :** créer, lister, filtrer par statut, récupérer, modifier, supprimer, accès non authentifié (401)

---

## 8. Docker

### Dockerfile
Multi-stage build :
1. **Stage `build`** — image Maven, compile et package le JAR
2. **Stage `runtime`** — image JRE slim, copie le JAR et l'exécute

### docker-compose.yml
Deux services :
- `postgres` — image officielle PostgreSQL, données persistées via volume
- `app` — image buildée depuis le Dockerfile, attend que postgres soit healthy

Credentials et config DB injectés via variables d'environnement.

**Objectif : `docker compose up` suffit pour lancer l'ensemble.**
