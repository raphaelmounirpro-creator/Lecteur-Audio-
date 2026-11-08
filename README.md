# Pulse Music

## [Télécharger l’APK Android — version 0.1.0](https://github.com/raphaelmounirpro-creator/Lecteur-Audio-/releases/download/v0.1.0/Pulse-Music-0.1.0-debug.apk)

**Android 8.0 minimum · APK de test · environ 15 Mo**

[Voir la préversion et les instructions](https://github.com/raphaelmounirpro-creator/Lecteur-Audio-/releases/tag/v0.1.0) · [Télécharger le SHA-256](https://github.com/raphaelmounirpro-creator/Lecteur-Audio-/releases/download/v0.1.0/SHA256SUMS.txt)

Le dépôt est privé : connectez-vous à un compte GitHub autorisé pour télécharger l’APK.

**Votre musique sur votre téléphone, même sans connexion.**

Pulse Music est une application Android native pour écouter et organiser les fichiers musicaux déjà présents sur votre appareil : titres, albums, artistes, favoris et playlists. Elle continue la lecture en arrière-plan et retrouve la file en pause au prochain démarrage.

Le dépôt **Lecteur-Audio-** contient le code de Pulse Music. La version **0.1.0** est une première version de développement : elle a été validée sur émulateur Android 11 ; les essais sur téléphone et les versions Android récentes restent à compléter.

**100 % gratuit** : aucun compte, abonnement, publicité, achat intégré, collecte de données ou service distant obligatoire. L'APK ne demande aucune permission Internet. Pulse Music ne fournit pas de catalogue musical : il lit vos propres fichiers.

## Aperçu

<table>
  <tr>
    <td align="center"><img src="docs/images/accueil.png" alt="Accueil de Pulse Music avec historique et mini-lecteur" width="270"></td>
    <td align="center"><img src="docs/images/lecteur.png" alt="Lecteur plein écran avec progression, commandes et file d'attente" width="270"></td>
  </tr>
  <tr><td align="center">Accueil et mini-lecteur</td><td align="center">Lecteur avec texte agrandi à 130 %</td></tr>
</table>

Captures réelles de l'émulateur avec un fichier WAV synthétique de validation. Aucun titre de démonstration n'est inclus dans l'application. Un fichier devenu indisponible reste visible dans l'historique pour préserver ses références.

## Pour commencer

1. Télécharger l'APK avec le lien ci-dessus et l'installer sur Android, ou le compiler avec les instructions ci-dessous.
2. Copier vos fichiers musicaux dans le dossier Musique du téléphone et laisser Android les indexer.
3. Ouvrir Pulse Music, autoriser l'accès à l'audio, puis choisir **Actualiser la musique**.
4. Toucher un titre pour le lire. Utiliser son menu pour l'ajouter à une playlist ou à la file d'attente.

Les favoris, playlists et écoutes restent sur l'appareil après fermeture. Désinstaller l'application efface ses données internes, sans supprimer vos fichiers musicaux.

L'APK et son empreinte SHA-256 sont regroupés dans la [préversion de test 0.1.0](https://github.com/raphaelmounirpro-creator/Lecteur-Audio-/releases/tag/v0.1.0). Son accès suit les droits du dépôt privé. Il s'agit d'un APK de débogage destiné aux essais.

## Première version de développement

- Scan des vrais fichiers musicaux indexés par Android MediaStore, avec titre, artiste, album et pochette disponible.
- Bibliothèque, albums, artistes, favoris et recherche réactive dans Room.
- Playlists persistantes : création, renommage, suppression confirmée, ajout, retrait et ordre des titres.
- Media3/ExoPlayer dans un MediaSessionService : lecture, pause, précédent/suivant, progression, répétition, aléatoire, file modifiable, notification et intégration des commandes système.
- Mini-lecteur et lecteur complet, sans instance audio créée par les écrans.
- Historique récent, temps réellement joué, classements des titres et artistes.
- Sauvegarde de la file et de la position ; restauration en pause, désactivable dans les paramètres.
- Interface sombre en français. Données stockées sur l'appareil, sauvegarde cloud Android désactivée.

Ces fonctionnalités sont implémentées ; les vérifications effectivement exécutées sont consignées dans le [rapport de validation](docs/VALIDATION.md). Le premier lot a passé **9 tests JVM et 4 tests Android sur émulateur**. Android Lint relève 0 erreur et 19 avertissements non bloquants. Cela ne remplace pas les essais sur téléphone.

Le [journal des versions](CHANGELOG.md), la [feuille de route](docs/ROADMAP.md) et le [cahier des charges complet](PULSE_MUSIC.md) détaillent le périmètre actuel et les évolutions prévues.

## Installation et compilation

Prérequis gratuits : Android Studio ou SDK Android en ligne de commande, JDK 17, plateforme Android 36, Build Tools 35, accès Internet pour télécharger les dépendances de développement. L'application installée fonctionne hors ligne. Android 8.0/API 26 minimum.

Ouvrir ce dossier dans Android Studio, sélectionner JDK 17 pour Gradle, synchroniser, puis lancer `app` sur un émulateur ou téléphone.

```bash
git clone https://github.com/raphaelmounirpro-creator/Lecteur-Audio-.git
cd Lecteur-Audio-
```

En ligne de commande, définir `JAVA_HOME` et `ANDROID_HOME` (ou renseigner `sdk.dir` dans un `local.properties` non versionné), puis :

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest
.\gradlew.bat connectedDebugAndroidTest
```

Sur Linux ou macOS : `bash ./gradlew testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest`.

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

La règle **100 % gratuit** dans `PULSE_MUSIC.md` et `AGENTS.md` s'applique à toutes les évolutions. Les bibliothèques et sources officielles sont recensées dans [DEPENDENCIES.md](docs/DEPENDENCIES.md), avec un [inventaire des licences runtime](docs/RUNTIME_LICENSES.md). La licence de publication du code propre à Pulse Music n'est pas encore choisie ; les licences des dépendances ne définissent pas celle du projet.

Pour régénérer l'inventaire des dépendances et de leurs licences POM : exécuter `:app:dependencyInventory`, puis `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/audit-licenses.ps1`. L'audit vérifie aussi les licences héritées des parents Maven et échoue si une licence reste absente. Actualiser la copie embarquée dans `app/src/main/assets/licenses/` avant distribution.

## Vérification automatique GitHub

Le workflow [Android CI](.github/workflows/android.yml) exécute les tests JVM, Android Lint, la compilation de l'application et celle des tests instrumentés à chaque push ou pull request. Il peut également être lancé manuellement depuis l'onglet Actions.

Il ne lance pas d'émulateur : les quatre tests instrumentés doivent être exécutés sur un appareil ou émulateur avec les commandes ci-dessus. Le workflow ne publie ni APK, ni release, ni clé de signature. Aucun secret n'est nécessaire à cette compilation de débogage.
