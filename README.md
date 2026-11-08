# Pulse Music

Application Android native de lecture musicale locale. Projet en cours de développement à partir de `PULSE_MUSIC.md`. Aucun compte, publicité, abonnement ou service distant. Aucune permission Internet.

## Première version de développement

- Scan des vrais fichiers musicaux indexés par Android MediaStore, avec titre, artiste, album et pochette disponible.
- Bibliothèque, albums, artistes, favoris et recherche réactive dans Room.
- Playlists persistantes : création, renommage, suppression confirmée, ajout, retrait et ordre des titres.
- Media3/ExoPlayer dans un MediaSessionService : lecture, pause, précédent/suivant, progression, répétition, aléatoire, file modifiable, notification et intégration des commandes système.
- Mini-lecteur et lecteur complet, sans instance audio créée par les écrans.
- Historique récent, temps réellement joué, classements des titres et artistes.
- Sauvegarde de la file et de la position ; restauration en pause, désactivable dans les paramètres.
- Interface sombre en français. Données stockées sur l'appareil, sauvegarde cloud Android désactivée.

Ces fonctionnalités sont implémentées ; les vérifications effectivement exécutées sont consignées dans `docs/VALIDATION.md`.

## Installation et compilation

Prérequis gratuits : Android Studio ou SDK Android en ligne de commande, JDK 17, plateforme Android 36, Build Tools 35, accès Internet pour télécharger les dépendances de développement. L'application installée fonctionne hors ligne. Android 8.0/API 26 minimum.

Ouvrir ce dossier dans Android Studio, sélectionner JDK 17 pour Gradle, synchroniser, puis lancer `app` sur un émulateur ou téléphone.

En ligne de commande, définir `JAVA_HOME` et `ANDROID_HOME` (ou renseigner `sdk.dir` dans un `local.properties` non versionné), puis :

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest
.\gradlew.bat connectedDebugAndroidTest
```

Si le lanceur UTP de Gradle ne démarre pas sur ce PC, les mêmes tests instrumentés peuvent être installés et exécutés directement avec ADB :

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/test-device.ps1 -Serial emulator-5556
```

Adapter le numéro de série à `adb devices`. Ce script vérifie le résultat du runner et conserve son rapport dans `output/qa/instrumentation.txt`.

Sur ce PC, `scripts/build.ps1` détecte également les outils préexistants du dossier Sport et conserve ses caches dans `.tools/` de Pulse Music :

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/build.ps1
```

Le paramètre `-ExecutionPolicy Bypass` s'applique uniquement au processus lancé ; il ne modifie pas la stratégie Windows permanente. Le script utilise une clé de débogage locale si elle existe, sinon le comportement Android standard. Ne jamais utiliser la clé de débogage pour une publication définitive.

APK produit : `app/build/outputs/apk/debug/app-debug.apk`. Il s'agit d'un APK de développement, pas d'une release de production. Installation :

```powershell
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Copier vos morceaux dans le dossier Musique du téléphone, ouvrir Pulse Music, autoriser l'accès audio et sélectionner **Actualiser la musique**. L'indexation système doit avoir détecté les fichiers. Aucun morceau de démonstration n'est livré.

## Permissions

`READ_MEDIA_AUDIO` à partir d'Android 13, `READ_EXTERNAL_STORAGE` jusqu'à Android 12L. Autorisations de service audio au premier plan et verrou de veille pour la lecture écran verrouillé. Aucun accès général aux fichiers, réseau, contacts, localisation ou microphone. En cas de refus définitif, réactiver l'audio dans les paramètres Android de l'application.

## Architecture

Un module `app`, MVVM et Repository. `core/model` définit le contrat `MusicSource`, les ressources et règles d'identité ; `data/source` interroge MediaStore ; `data/database` contient Room ; `data/repository` rapproche et organise les données. `playback` possède le lecteur et expose un contrôleur de session. `feature/MusicViewModel.kt` fournit les états observés par les écrans de `navigation`. `core/designsystem` contient le thème et composants partagés. DataStore conserve les préférences.

Room exporte son schéma dans `app/schemas`. La base commence en version 1 ; aucun historique antérieur n'existe à migrer. Toute modification future du schéma doit fournir une migration et un test de conservation des données. Aucune migration destructive de secours.

## Identités et fichiers absents

Chaque titre possède un UUID interne, une source, un identifiant externe et une URI actuelle. L'empreinte SHA-256 du contenu permet le rapprochement après déplacement. L'identifiant MediaStore seul ne suffit jamais : s'il désigne un contenu remplacé, une nouvelle identité est créée. Une correspondance ambiguë entre plusieurs fichiers identiques n'est pas fusionnée automatiquement. Les fichiers absents deviennent indisponibles ; leurs favoris et références de playlist restent conservés.

Limites : le premier scan et les actualisations lisent entièrement les fichiers pour calculer leur empreinte, ce qui peut prendre du temps sur une grande collection. Une modification des métadonnées intégrées change le contenu et donc l'empreinte ; l'identité ne sera pas automatiquement retrouvée. Pas de reconnaissance acoustique, fusion de doublons ou suivi garanti après réencodage. Les fichiers non lisibles sont ignorés et les anciennes références deviennent indisponibles.

## Écoutes et reprise

Une session d'écoute est créée à chaque transition de morceau dans le service, indépendamment des écrans. Seul le temps pendant lequel ExoPlayer lit réellement est ajouté, par incréments monotones ; une recherche dans le titre ne rajoute pas de temps. Une lecture compte une seule fois après 30 secondes jouées, ou la moitié de la durée pour un titre plus court. Durée inconnue : seuil de 30 secondes. Les mises à jour utilisent le même identifiant d'événement, sans doublon sur navigation ou rotation.

La file est sauvegardée chaque seconde et à l'arrêt normal du service. Une interruption brutale peut perdre la dernière seconde ; l'arrêt forcé Android interrompt la musique. La restauration omet les fichiers devenus indisponibles et ne démarre jamais automatiquement le son. Les codecs réellement pris en charge dépendent de Media3 et du téléphone.

## Limites et prochaines étapes

- Les résultats de recherche utilisent `LIKE` avec échappement des caractères `%` et `_`, sans index plein texte : à mesurer sur les grandes collections avant d'ajouter FTS. La normalisation des accents reste à améliorer.
- Validation matérielle Bluetooth, casque, appels entrants et versions Android récentes à compléter selon `docs/VALIDATION.md`.
- Présentation optimisée d'abord pour téléphone ; une navigation dédiée aux grandes tablettes reste à développer.
- Export/import des playlists et sauvegarde manuelle non implémentés. Désinstaller l'application efface les données internes.
- Pas de serveur NAS, streaming, authentification distante ou téléchargement dans cette version.

Pour le NAS : ajouter `NasMusicSource` compatible OpenSubsonic et son routage par identifiant de source, puis pagination, disponibilité distante, téléchargement et stockage sécurisé des identifiants. Le Repository résout déjà une ressource de lecture par identifiant interne, via le contrat de source ; la V1 ne branche que MediaStore. La séparation de source permet de conserver l'essentiel des écrans. Privilégier Navidrome auto-hébergé et vérifier toutes les licences avant intégration.

La règle **100 % gratuit** dans `PULSE_MUSIC.md` et `AGENTS.md` s'applique à toutes les évolutions. Les bibliothèques et sources officielles sont recensées dans `docs/DEPENDENCIES.md`.

Pour régénérer l'inventaire des dépendances et de leurs licences POM : exécuter `:app:dependencyInventory`, puis `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/audit-licenses.ps1`. L'audit vérifie aussi les licences héritées des parents Maven et échoue si une licence reste absente. Actualiser la copie embarquée dans `app/src/main/assets/licenses/` avant distribution.
