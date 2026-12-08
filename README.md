# Métropole Mobilité · Liquid

> Projet personnel non officiel. Aucun lien avec la Métropole, Cityway ou FranceConnect.

![Maquettes conceptuelles — non issues d'une exécution de l'application](docs/preview.svg)

## v0.1.0-alpha — Graphite

Première expérimentation de personnalisation locale : 12 couleurs et 5 rayons de coins modifiés dans les ressources Android compilées. En-têtes et panneau d'accueil graphite, navigation inférieure sombre, accent orange et cartes de recherche arrondies.

**Important :** ces illustrations sont des objectifs graphiques, pas des captures d'un APK installé. Le mode AMOLED intégral, le flou dynamique, la réfraction, les animations et la navigation flottante ne sont pas implémentés.

## Construire localement

Pré-requis : Python 3, Android SDK Build Tools (zipalign et apksigner), trois APK d'origine provenant de votre propre installation du 17 juillet 2025, vérifiés par SHA-256. Aucun APK propriétaire n'est distribué.

```bash
python3 patch.py /chemin/vers/apk-originaux ./unsigned
```

Le script produit trois APK non signés, à aligner et signer avec une même clé personnelle avant toute installation sur un appareil de test. Voir [BUILD.md](BUILD.md). Ne remplacez pas l'application officielle utilisée pour les titres de transport.

## Vérification

Sur les trois APK fournis pour le développement : CRC ZIP valides en entrée et sortie ; seules les six ressources prévues ont changé dans le contenu du base APK. Le code DEX et les bibliothèques natives sont inchangés. Les splits n'ont subi aucun changement de contenu hors métadonnées de signature. Aucun test d'installation ni rendu Android réel n'a été réalisé. L'authentification, Google Maps et la billetterie ne sont pas garanties après re-signature.

## Périmètre

Aucun changement des API, de la logique de paiement, de validation des titres ou des mécanismes d'authentification. Aucun contournement de vérification de signature. Les ressources d'origine, marques et applications demeurent la propriété de leurs titulaires.

## Nouvelle approche : module LSPosed (v0.2.0-dev)

Le développement privilégie désormais un module séparé, sans re-signature de l'application officielle. Voir [architecture, provenance GlassLayer et compilation](docs/LSPOSED.md). Version expérimentale, compilation et rendu à valider.

## v0.9.0-alpha — finition expérimentale

Module LSPosed indépendant, shader GlassLayer sous GPL-3.0. Les captures utilisateur v0.6/v0.7 confirment le flou de la carte et les journaux v0.6 confirment `GLASS_RENDERED`. La v0.9 étend le même fond aux raccourcis et à la recherche de l'accueil, ajoute une palette limitée aux composables du menu, et une animation native de sélection. Ces changements restent à vérifier sur appareil. Les écrans d'identification, paiement, titres et WebViews officielles ne sont pas modifiés. [Releases](https://github.com/Vadinyt/MetropoleMobilite-Liquid/releases) · [Détails](docs/LSPOSED.md).
