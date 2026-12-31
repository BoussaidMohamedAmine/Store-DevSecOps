# Hanout — renforcement de la chaîne logicielle

## Périmètre et preuves

La branche de revue repart de `fe9b795e16813385388f4d190c069860b40ba0b0`.
Aucune modification du code métier, de la base, du chatbot ou des expériences OWASP existantes.
Les contrôles et seuils historiques de Hanout sont conservés ; les résultats nouveaux ne doivent pas être attribués au workflow historique.

- [PR nº 2 fusionnée](https://github.com/BoussaidMohamedAmine/Store-DevSecOps/pull/2).
- [Run main 52952538224](https://github.com/BoussaidMohamedAmine/Store-DevSecOps/actions/runs/52952538224) : cinq jobs réussis, attestation GitHub créée.
- [Run négatif 52846015133](https://github.com/BoussaidMohamedAmine/Store-DevSecOps/actions/runs/52846015133) : tests et SAST en échec, livraison ignorée. La livraison est également réservée à main ; ce cas négatif ne prouve pas à lui seul une décision de livraison sur main.
- Vérification indépendante de l'artefact publié : JAR SHA-256 `b7dbea81b0b64070570155b21cdca7f02eb7479f9961cdd22c2d5569399095a5`. GitHub CLI a accepté l'original en contrôlant dépôt, workflow, commit, ref main et runner GitHub. Une copie altérée a reçu HTTP 404 pour son empreinte, puis l'original a été revérifié. La copie modifiée n'est pas publiée.
- Les rapports archivés contiennent **62 packages Java, 0 CVE Java ; 25 packages OS, 66 occurrences CVE OS (11 HIGH, 34 MEDIUM, 21 LOW, 0 CRITICAL)**. Les 11 HIGH sont sans version corrigée indiquée. Le scan SAST contient deux INFO (images de base non épinglées), zéro ERROR ; Gitleaks 0 ; Trivy Dockerfile 1 LOW (healthcheck). Le workflow historique ignore les HIGH/CRITICAL sans correctif pour l'image, pas pour les dépendances JAR.
- SBOM Syft : 63 composants JAR (62 purl Maven), 1 617 composants image (88 purl). Ce sont des inventaires, non des rapports CVE. Le scan Trivy effectué localement sur les deux SBOM a trouvé 62 puis 88 packages et zéro CVE avec une **base du 27 décembre**, antérieure à la base du run du 31 décembre : ni ce résultat ni l'avertissement de Trivy sur les SBOM tiers ne contredisent les 66 résultats historiques. La nouvelle CI effectuera les scans avec sa propre base à jour.
- Matrice CVE : 66 lignes, 41 CVE distinctes, EPSS trouvé pour 41, 0 CVE listée dans le snapshot KEV du 30 décembre. L'absence du catalogue KEV n'est pas une preuve d'absence d'exploitation. EPSS est une probabilité estimée, pas une gravité. Sources [FIRST EPSS](https://www.first.org/epss/api), [CISA KEV](https://www.cisa.gov/known-exploited-vulnerabilities-catalog).

## Nouveau parcours CI

```mermaid
flowchart LR
  G[PR ou push] --> B[Maven / JUnit]
  G --> S[Semgrep]
  G --> K[Gitleaks]
  B --> I[Image contenant le JAR testé]
  I --> T[Trivy JAR, image, Dockerfile]
  I --> SB[Syft CycloneDX]
  SB --> TS[Trivy SBOM JAR + image]
  B --> E{Contrôle des preuves}
  S --> E
  K --> E
  T --> E
  TS --> E
  E -->|BLOCK| D[Diagnostics]
  E -->|PASS, push main| A[Attestation GitHub]
  A --> V[Vérification indépendante + rejet copie altérée]
  V --> R[Archive de livraison approuvée]
```

- `collect_junit.py` publie uniquement les compteurs, pas les propriétés JVM.
- `validate_supply_chain.py` refuse rapports absents, malformés, inventaires vides, erreurs, tests échoués, findings bloquants et empreinte JAR incohérente. Il conserve les HIGH/CRITICAL non corrigés de l'image comme risques explicites.
- Cible Docker `ci` utilise le JAR déjà testé, compare octet par octet le JAR contenu dans l'image (conteneur créé sans le démarrer) et archive l'identifiant d'image. Cible par défaut construit toujours depuis les sources.
- Le job de validation est prérequis de l'attestation. Le job séparé de vérification exige exactement l'artefact attesté et une décision PASS liée à son empreinte. Une copie altérée est rejetée, avec recontrôle de l'original ; une panne arbitraire du réseau n'est pas une preuve négative. L'archive `hanout-livraison-verifiee` n'est produite qu'après succès.
- 19 tests synthétiques du moteur de politique ont réussi localement. Actionlint réussi. L'ancien dossier de preuves échoue comme attendu en l'absence du résumé JUnit et de la preuve du JAR exact dans l'image ; il n'est pas converti en preuve nouvelle.
- Nouveau workflow **non exécuté sur GitHub** avant revue et push. Aucun résultat CI vert revendiqué pour cette branche. La nouvelle cible Docker n'a pas été construite localement. Les tests OWASP existants n'ont pas été rejoués.
- Les avertissements résiduels restent explicites : images de base par tag (à épingler dans une évolution après contrôle), healthcheck distroless absent, CVE non corrigées, déploiement local. La provenance atteste une construction, pas l'absence de vulnérabilités ni un niveau SLSA.

## Validation après revue

1. Examiner la branche, notamment le workflow et la politique.
2. Push sur une branche et PR vers main (sans fusion automatique). Les quatre jobs existants, puis `verification-preuves`, doivent réussir.
3. Après approbation, fusionner ; le run main doit attester puis vérifier le JAR et produire `hanout-livraison-verifiee`. Exiger ce résultat avant remise de l'artefact.
4. Télécharger les rapports, vérifier les empreintes, conserver le résultat de refus de copie modifiée. Un test négatif ou une erreur restent visibles. Vérifier la protection de main avec le propriétaire du dépôt ; aucun changement des réglages GitHub par cette revue.
