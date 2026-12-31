# Modèle de menaces STRIDE — Hanout

Périmètre : version corrigée locale et chaîne de construction. Les contrôles ci-dessous proviennent du code, de Docker Compose, de l'audit et des résultats historiques ; les améliorations de la branche sont identifiées comme proposées/non encore exécutées sur CI.

```mermaid
flowchart LR
  U[Client navigateur] -->|F1 HTTP loopback + JWT| A[API Spring Boot]
  M[Administrateur] -->|F1 JWT ADMIN| A
  A -->|F2 SQL paramétré| DB[(H2 ou PostgreSQL)]
  A -->|F3 requêtes LLM| L[Ollama local]
  L -->|Sortie non fiable / outils| A
  DEV[Développeur] -->|F4 PR / push| GH[GitHub]
  GH -->|F5 build non privilégié| CI[Runner CI]
  CI -->|F6 dépendances + images| DEP[Registres et bases CVE]
  CI -->|F7 candidat, preuves, attestation| ART[Livraison vérifiée]
```

Actifs : comptes, hashes BCrypt, JWT et secret associé, commandes/adresses, remises, contexte du chatbot, sources, Maven/JAR, image Docker, SBOM et rapports, attestation. F1 isole le navigateur de l'API ; F2 sépare processus et base ; F3 considère le modèle non fiable ; F4 distingue PR et main ; F5 limite les permissions des jobs ; F6 dépend de fournisseurs externes ; F7 distingue un artefact candidat d'une livraison autorisée.

| STRIDE | Menace | Contrôle démontré ou prévu | Limite/risque |
|---|---|---|---|
| S — Spoofing | Faux JWT, usurpation admin | Signature JWT, rôle serveur, BCrypt | Jeton volé valable jusqu'à expiration |
| T — Tampering | SQL injection, modifications non autorisées | Requêtes préparées, contrôle propriétaire/statut | Régression à surveiller |
| R — Repudiation | Origine JAR ou décision CI non prouvée | Attestation historique vérifiée indépendamment ; journal décision et empreintes proposés | Nouveau job à valider |
| I — Information disclosure | IDOR, code promo, secrets Git | Filtrage par identité, aucun secret dans prompt, Gitleaks | sessionStorage / absence HTTPS pour labo local |
| D — Denial of service | Brute force, saturation LLM, scan en panne | Rate limiting, taille des entrées, timeouts CI et refus des preuves manquantes | Compteurs en mémoire ; saturation distribuée non validée |
| E — Elevation of privilege | Inscription ADMIN, remises arbitraires | Rôle CUSTOMER imposé, outils bornés par serveur | Tests LLM réels limités |
| S/T | Dépendance compromise | SHA outils et Actions, Trivy/SBOM | Tags Docker non épinglés et CVE non corrigées |
| T/R | Substitution de JAR entre build et image | Nouvelle cible CI, comparaison SHA-256 et gate proposé | Build et job GitHub à exécuter |
| I/E | Secrets privilégiés exposés PR | Permissions read, attestation uniquement push main | Protection main à vérifier avec propriétaire |
| T/R | Livraison modifiée ou rapport incomplet | Original attesté, copie altérée rejetée sur archive historique ; gate complet et job proposés | Validation du nouveau run nécessaire |

Priorités : P1 protéger identité, données client, intégrité de livraison et gérer les HIGH non corrigés ; P2 protection main, épinglage des images de base, révision des dépendances et santé runtime ; P3 résilience et exploitation production si l'application devait être déployée. Le labo est volontairement local : pas de garantie production.
