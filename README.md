# ISSAS — Audit interne ESG (auto-évaluation)

Outil d'**audit interne et d'auto-évaluation ESG** fondé sur **ISO 14001** (environnement) et **ISO 26000** (responsabilité sociétale).
**Un seul acteur** : l'auditeur interne. Aucune certification, aucune validation externe, aucun rôle multiple.

Spring Boot 3.3 · Thymeleaf · Chart.js · données en mémoire (réinitialisées à chaque redémarrage) · FR / EN / AR (RTL).

## Lancer
Prérequis : JDK 17+, Maven 3.9+.

    mvn spring-boot:run

Puis ouvrir http://localhost:9080 (le port se change dans `application.properties`).

Compte de démonstration : **audit@issas.tn** / **Issas@2026**

## Fonctionnement
1. **Cycles d'audit** : créer / activer / clôturer un cycle annuel et choisir les entités auditées.
2. **Auto-évaluation** : noter 24 critères (niveaux 0 à 4, poids 1 à 3), ajouter des notes, marquer comme terminée.
3. **Preuves** : joindre des documents (pdf, doc(x), xls(x), csv, txt, png, jpg ; 10 Mo) aux critères.
4. **Résultats** : score par pilier E / S / G et score global pondéré (40/30/30 modifiable), niveaux de maturité internes.
5. **Analyse et plan d'actions** : écarts classés, recommandations, projection, suivi (responsable, échéance, statut).
6. **Rapports** : synthèse ou rapport par entité, imprimable en PDF.

Niveaux de maturité (indicateurs internes, pas une certification) : Leader ≥ 80, Avancé ≥ 65, En progression ≥ 50, En développement ≥ 35, Initial < 35.

## Page publique (`/home`)
Contient l'information complète sur **ISO 14001** (cycle PDCA, clauses 4 à 10, avantages, correspondance avec les critères ISSAS)
et **ISO 26000** (7 principes, 7 questions centrales, correspondance), une comparaison des deux normes, le contexte tunisien, la méthode, une FAQ et les sources.

### Ajouter vos images
Toutes les images sont dans `src/main/resources/static/img/slots/`. Remplacez un fichier par le vôtre **en gardant le même nom**.
Voir **IMAGES.md** pour la liste et les tailles conseillées.

## Structure
    src/main/java/com/issas        model, service (scoring, analyse, i18n), web (contrôleurs), config
    src/main/resources/templates   pages Thymeleaf (fragments/layout.html = navbar, pied de page)
    src/main/resources/static      css/app.css (palette verte/brune/crème), js/app.js, img/slots
    src/main/resources/messages*   textes EN / FR / AR

## Limites connues
- Données en mémoire ; mots de passe en clair (démo) — à remplacer (base de données, hachage) pour un usage réel.
- Les déclarations sur ANPE, ANME et INPDP (page publique) n'ont pas été vérifiées auprès des sources officielles.
