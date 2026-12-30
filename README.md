# ISSAS — plateforme d'audit interne ESG fondée sur des données

ISSAS (Intelligent System for Sustainability Assessment and Scoring) calcule automatiquement les scores ESG
d'une organisation à partir de **données mesurées** (consommations, effectifs, accidents, audits, conformité…).
**Aucune IA** : uniquement des formules et des seuils de référence fixes, modifiables et documentés.

## Lancer

    mvn spring-boot:run

Puis ouvrir http://localhost:9080 (le port se change dans `application.properties`).
Compte de démonstration : `audit@issas.tn` / `Issas@2026`. Les données sont en mémoire (remises à zéro au redémarrage).
Au premier démarrage, **aucune donnée de mesure n'existe** : seules les entités et les cycles servent de structure.

## Comment ça marche

1. **Collecte de données** (page `/questionnaires`) : on saisit des chiffres (kWh, litres, heures, nombre d'accidents…) et des faits (oui/non).
2. **Moteur de calcul** (`com.issas.engine`, sans dépendance Spring) :
   - données brutes → métriques dérivées (énergie totale, émissions Scope 1/2, TF/TG, parts, écarts, tendances vs cycle précédent) ;
   - chaque **composante** reçoit un score 0–100 : valeur à maximiser = 0 au seuil « pire », 100 à la cible (linéaire) ; valeur à minimiser = l'inverse ; fait oui/non = 100 ou 0 ;
   - **indicateur** = moyenne pondérée de ses composantes (évalué si ≥ 50 % du poids a des données) ;
   - **pilier** = moyenne des indicateurs pondérée par leur poids (1 à 3, inchangés) ;
   - **score global** = moyenne pondérée E/S/G (40/30/30 par défaut, réglable).
3. **Données manquantes** : jamais comptées comme zéro ni estimées. Elles baissent la *couverture des données* ; sous 60 %, aucun niveau de maturité n'est attribué (« Données insuffisantes »).
4. **Contrôles de cohérence** : une valeur impossible (ex. électricité renouvelable > électricité totale) est signalée et exclue du calcul.
5. **Résultats, plan d'actions, rapports** : recommandations générées par règles à partir du composant le plus faible de chaque indicateur sous 70/100, avec valeur mesurée et cible.

Les 24 indicateurs (E1–E8, S1–S8, G1–G8) gardent leurs codes, poids et références ISO. Leurs données, formules et seuils sont
définis dans `engine/Catalog.java` et visibles dans l'onglet « Méthode de calcul » de la collecte.

## Paramètres modifiables (page Paramètres)

- poids E/S/G ;
- **facteurs d'émission et de conversion** (gazole, essence, GPL, gaz naturel, électricité du réseau). Les valeurs par défaut sont des ordres de grandeur
  (IPCC pour les combustibles ; ~0,468 kgCO₂/kWh pour le réseau tunisien, moyenne IEA citée dans la littérature) : **à remplacer par les facteurs de votre inventaire** ;
- **seuils « pire » / cible** de chaque composante chiffrée. Ce sont des repères ISSAS à valider pour votre secteur, pas des limites réglementaires.

## Limites à connaître

- Les intensités (énergie, eau, carbone) sont rapportées au chiffre d'affaires (kDT) : l'inflation peut les améliorer artificiellement. Une unité d'activité physique (tonnes produites…) serait plus fiable.
- Stockage en mémoire uniquement (comme le projet d'origine).
- Tests du moteur : `mvn test` (`EngineTest`).

## Structure

    engine/   Catalog (24 indicateurs, données, seuils), Engine (calcul), Factors, résultats
    model/    Score, Campaign, Company, Evidence, …
    service/  ScoringService (appelle le moteur), AnalysisService (règles), DataStore, I18n
    web/      contrôleurs Thymeleaf (collecte, résultats, plan, rapports, paramètres…)
