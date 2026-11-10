# Feuille de route Pulse Music

## Implémenté dans la version locale 0.3.0

- Égaliseur corrigé : activé par les curseurs et profils, état réel et bandes de l’appareil affichés.
- Albums dans l’ordre disque/piste, artiste d’album, année et ajouts récents (schéma Room 3).
- Minuterie de sommeil, reprise après erreur de lecture, saut dans la file, « Tout lire » et « Aléatoire ».
- Titres indisponibles regroupés, liaison manuelle confirmée et retrait ; journal de diagnostic local.
- Performances sur grandes bibliothèques et code découpé par fonctionnalité.

Les contrôles réels figurent dans [VALIDATION_0.3.md](VALIDATION_0.3.md).

## Implémenté dans la version 0.2.0

- Refonte inspirée de la référence : fond bleu/violet, surfaces translucides, lecteur circulaire et albums en vinyles.
- Recherche sans accents, cache des empreintes, diagnostics des fichiers illisibles et pochettes mises en cache.
- Export/import de playlists et sauvegarde des favoris, humeurs, écoutes et réglages.
- Égaliseur et profils audio locaux ; mix d’humeur classés manuellement.
- Rail sur grand écran, lecteur adaptatif et libellés d’accessibilité.
- Licence MIT et signature de production locale avec scripts de récupération.

## Priorité suivante : essais sur téléphone réel

Android 13 et Android 15/16 : permissions, Bluetooth, appels, casque, verrouillage, batterie, TalkBack, minuterie et égaliseur selon les sorties audio. Le journal de diagnostic exportable aide à rapporter les problèmes. Effectuer la sauvegarde portable de la clé de production ; le propriétaire choisit et conserve son mot de passe de récupération.

## Améliorations musicales

Voir [AMELIORATIONS.md](AMELIORATIONS.md) : M3U8, règles de mix explicables, filtres de collection, empreinte du flux audio indépendante des tags, réglages audio plus fins et actions dans la notification.

## Évolution NAS — reportée

OpenSubsonic/Navidrome auto-hébergé, pagination, stockage sécurisé des identifiants, téléchargements reprenables et gestion du cache restent envisagés plus tard. Conserver le fonctionnement local et les écrans existants.

Toutes les évolutions restent soumises à la règle permanente **100 % gratuit**.
