# Hanout — matrice de conformité du projet DevSecOps

Référence : Projet 2 CCN SDIA, Pr. Bousselham. PASS historique = preuve GitHub ou audit existant examinée, LOCAL = vérification locale de cette revue, PRÊT = implémenté mais nouvelle CI non exécutée, À CONFIRMER = preuve manquante ; aucune note de soutenance ni conformité absolue revendiquée.

| Domaine | Preuve | Statut |
|---|---|---|
| API REST et base, application fonctionnelle | README, src, audit, tests JUnit | PASS historique |
| Threat model STRIDE / actifs / frontières / surfaces | docs/THREAT_MODEL.md | Documenté |
| CI push main + PR, Maven, JUnit | run 52952538224 | PASS historique |
| Permissions minimales et Actions épinglées | securite.yml | PASS historique |
| Protection main et validation revue | À vérifier avec propriétaire | À CONFIRMER |
| SAST avant/après et gate | audit, run négatif et main | PASS historique |
| Gitleaks scan Git historique et gate | rapport green : 0 ; aucune preuve de scénario secret injecté vérifiée ici | PARTIEL pour scénario négatif secret |
| SCA et classification des CVE | Trivy rapports, 66 lignes, CVE matrix enrichie, 41 EPSS | PASS historique + LOCAL |
| SCA avant/après sur dépendance volontairement vulnérable | Pas de preuve dédiée vérifiée | À CONFIRMER |
| SBOM CycloneDX JAR/image | Syft rapports du run | PASS historique |
| Trivy directement depuis SBOM | scans locaux sur archive, DB du 27/12 ; intégration CI nouvelle | LOCAL + PRÊT |
| Docker multi-stage nonroot, scan config/image | Dockerfile et rapports, distroless ; 11 HIGH unfixed, 1 LOW config | PASS historique avec limites |
| Base immuable Docker et preuve de reconstruction/test runtime | tags existants ; nouveau target CI préparé | PARTIEL |
| Gate négatif / correction / nouveau CI vert | 52846015133 échec, 52952538224 réussite | PASS historique |
| Attestation GitHub | livraison historique 52952538224 | PASS historique |
| Vérification indépendante et rejet artefact altéré | gh CLI sur JAR historique, original revérifié | LOCAL PASS |
| Contrôle fail-closed de complétude, politique seuils | 19 tests synthétiques, actionlint | LOCAL + PRÊT |
| Identité exacte du JAR testé dans image et archive approuvée | cible ci + candidate.json + nouveau job | PRÊT |
| Scénarios OWASP et chatbot | docs/AUDIT.md, 12 scénarios, limites des tests simulés/réels documentées | PASS audit existant |
| Rapport et support de soutenance | audit + présent document, rapport académique à intégrer | PARTIEL |
| Évidence et traçabilité | scripts, CVE, archive locale, liens aux runs | LOCAL ; CI nouvelle à confirmer |

Les preuves historiques de Hanout ne sont pas celles de SecureTask. Les scans anciens et actuels ne sont pas directement comparables sans contrôler les versions et dates des bases. L'énoncé exige des scénarios de supply chain ; les attaques applicatives ne remplacent pas les scénarios Gitleaks/SCA manquants. Ne pas déclarer 100 % de conformité tant que ces preuves ne sont pas examinées.
