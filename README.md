# ENSET Shop

Petite API e-commerce avec chatbot, support du projet « DevSecOps et sécurisation de la chaîne d'approvisionnement logicielle ».

> **Usage local uniquement.** La branche `vulnerable` contient des failles volontaires et ne doit jamais être déployée publiquement. Tous les comptes et mots de passe sont fictifs.

| Branche | Contenu |
|---|---|
| `vulnerable` | Version de départ, avec les failles à démontrer |
| `main` | Version corrigée, avec les mêmes tests d'attaque |

L'audit complet est dans `docs/AUDIT.md`, sur la branche `main`.

## Lancer l'application

Il faut Java 21. Maven est téléchargé automatiquement par `mvnw`.

```powershell
git switch main                      # ou : git switch vulnerable
.\mvnw.cmd package "-DskipTests"
java -jar target/shop.jar "--spring.profiles.active=demo"
```

Ouvrir ensuite http://localhost:8080. La base H2 est en mémoire : elle repart à zéro à chaque démarrage.

| Compte | Mot de passe | Rôle |
|---|---|---|
| `admin` | `admin-demo-2026` | ADMIN |
| `alice` | `alice-demo-2026` | CUSTOMER |
| `bob` | `bob-demo-2026` | CUSTOMER |

Pour le chatbot, installer [Ollama](https://ollama.com) puis télécharger le modèle (environ 2 Go) :

```powershell
ollama pull qwen2.5:3b
```

Sans Ollama, tout fonctionne sauf le chatbot, qui répond « Erreur 503 ».

### Avec Docker et PostgreSQL

```powershell
copy .env.example .env
docker compose up --build
```

## Lancer les tests

```powershell
.\mvnw.cmd test
```

- `ShopFunctionalTest` : fonctionnement normal, vert sur les deux branches.
- `SecurityScenariosTest` et `ChatbotScenariosTest` : chaque test lance une attaque et exige qu'elle échoue. Ils sont **rouges sur `vulnerable`** et **verts sur `main`**.

Attaquer le chatbot avec le vrai modèle, application lancée :

```powershell
python scripts/attaques_chatbot.py http://localhost:8080 5
```

## API

| Méthode et chemin | Accès |
|---|---|
| `POST /api/auth/register`, `POST /api/auth/login` | public |
| `GET /api/products`, `GET /api/products/{id}` | public |
| `POST`, `PUT`, `DELETE /api/products` | ADMIN |
| `GET /api/products/{id}/reviews` | public |
| `POST /api/products/{id}/reviews` | client connecté |
| `GET`, `POST`, `DELETE /api/orders` | client connecté, ses commandes seulement |
| `GET /api/admin/orders`, `PUT /api/admin/orders/{id}/status` | ADMIN |
| `POST /api/chat` | client connecté |

Ces règles d'accès sont celles de `main`. La branche `vulnerable` ne les respecte pas : c'est l'objet de l'audit.
