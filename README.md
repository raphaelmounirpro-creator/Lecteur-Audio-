# Pulse Music

## [Télécharger l’APK Android 0.2.0 — mise à jour debug](https://github.com/raphaelmounirpro-creator/Lecteur-Audio-/releases/download/v0.2.0/Pulse-Music-0.2.0-debug.apk)

**Android 8.0 minimum · Préversion de test · environ 15 Mo.** Cet APK conserve la signature debug de la version 0.1.0 pour permettre sa mise à jour. Le dépôt reste privé : connectez-vous à un compte GitHub autorisé pour télécharger les fichiers.

[Notes et fichiers de la version 0.2.0](https://github.com/raphaelmounirpro-creator/Lecteur-Audio-/releases/tag/v0.2.0) · [Empreintes SHA-256](https://github.com/raphaelmounirpro-creator/Lecteur-Audio-/releases/download/v0.2.0/SHA256SUMS-0.2.0.txt)

Une candidate signée avec la clé de production figure aussi dans les fichiers de la préversion. Sa signature est différente : lire [la procédure de changement de variante](docs/PRODUCTION.md) et sauvegarder vos données avant toute désinstallation.

Pulse Music lit et organise les fichiers musicaux du téléphone, entièrement hors ligne. Aucun compte, abonnement, achat intégré, publicité, collecte ou service externe obligatoire. L’application ne fournit pas de catalogue musical et ne demande aucune permission Internet.

## Interface et fonctions

L’interface bleu nuit/violet reprend la direction visuelle fournie par l’utilisateur : surfaces translucides, lecteur circulaire et collection d’albums en vinyles numériques. Elle utilise les vraies métadonnées et pochettes de la bibliothèque, sans faux artistes ou recommandations inventées.

<table>
  <tr><td><img src="docs/images/v02-collection.png" alt="Collection de vinyles Pulse Music" width="260"></td><td><img src="docs/images/v02-player.png" alt="Lecteur circulaire Pulse Music" width="260"></td></tr>
</table>

Captures natives avec fichiers de test : [égaliseur](docs/images/v02-equalizer.png), [paysage](docs/images/v02-landscape.png) et [grand écran](docs/images/v02-tablet.png). Aucun morceau de démonstration n’est embarqué dans l’APK.

- Bibliothèque locale : titres, albums, artistes, favoris, playlists et recherche avec accents normalisés.
- Media3/ExoPlayer dans un service indépendant : lecture, pause, précédent/suivant, progression, aléatoire, répétition, file modifiable, notification et commandes système.
- Reprise de la file et de la position en pause, sans lecture automatique à l’ouverture.
- Égaliseur basses/médiums/aigus de −12 à +12 dB, activable, avec profils nommés sauvegardés. Les fréquences et limites réelles dépendent de l’effet fourni par l’appareil ; une absence de prise en charge est signalée. Un gain élevé peut saturer le son.
- Mix Calme, Énergie, Concentration et Entraînement : classez vos morceaux depuis leur menu d’actions, puis choisissez une humeur à l’accueil. Ce classement est manuel, local et modifiable ; il n’utilise aucune API d’IA.
- Collection interactive : touchez un vinyle pour ouvrir l’album et lancer ses titres.
- Historique, temps réellement joué et classements persistants.
- Navigation par rail sur grand écran et lecteur en deux colonnes en paysage/tablette. Libellés d’accessibilité, curseurs natifs ajustables et contenu défilant avec grands caractères.

## Utilisation

1. Installer l’APK debug pour mettre à jour une ancienne installation debug.
2. Copier les fichiers musicaux sur le téléphone et laisser Android les indexer.
3. Autoriser l’accès audio et choisir **Actualiser la musique**.
4. Toucher un titre ; son menu permet l’ajout à une playlist, à la file ou à un mix d’humeur.
5. Ouvrir **Paramètres → Égaliseur et profils audio** pour régler le son.

Le mini-lecteur reste accessible pendant la navigation. L’interface n’a pas besoin d’authentification.

## Bibliothèque et grandes collections

Le scan utilise MediaStore hors du thread principal. L’identité interne UUID reste distincte de l’identifiant MediaStore, de la source et de l’URI de lecture. Un index FTS4 normalisé permet de rechercher « ecole » pour « École » et « coeur » pour « Cœur ». Les mots sont recherchés par préfixes, combinés entre eux ; les 500 premiers résultats sont affichés pour les requêtes larges. Les requêtes de ponctuation utilisent une recherche littérale avec échappement.

Le rapprochement des identités est indexé par empreinte plutôt qu’une comparaison de chaque titre avec tous les autres. Le scan réutilise les empreintes si taille, date de modification et génération MediaStore disponible sont inchangées. **Analyse complète** relit tous les fichiers : elle reste nécessaire si un contenu a été remplacé sans changement observable de ces métadonnées. Modifier les tags intégrés ou réencoder un fichier change son empreinte ; la conservation de son identité n’est alors pas garantie.

Les fichiers nouveaux ou modifiés sont sondés avec MediaExtractor avant indexation. Les fichiers illisibles sont signalés dans Paramètres, sans supprimer leurs anciens favoris ou références de playlist. Une corruption située plus loin dans un flux peut n’être détectée qu’à la lecture et être remontée par Media3.

Les pochettes sont décodées hors du thread principal, échantillonnées à 512 px maximum et mises en cache en mémoire (16 Mo). Les images intégrées au fichier servent de repli lorsqu’une pochette d’album n’est pas disponible. Les fichiers audio ne sont jamais effacés par l’application.

## Sauvegardes et restauration

Dans **Paramètres → Sauvegardes locales** :

- **Exporter les playlists** : listes, ordre et métadonnées d’identification des morceaux associés.
- **Tout sauvegarder** : playlists, favoris, humeurs, écoutes, préférence de reprise et égaliseur/profils.
- **Importer une sauvegarde** : sélectionner un JSON Pulse Music et confirmer sa fusion.

La destination est choisie avec le sélecteur de documents Android, sans accès général aux fichiers ni cloud imposé. Le JSON ne contient pas les fichiers audio, les droits d’accès aux URI ou la file de lecture courante. Il peut contenir votre historique musical : conservez-le dans un emplacement adapté.

L’import valide le format, les tailles et les références avant d’écrire. Les données Room sont fusionnées dans une transaction, sans supprimer les playlists actuelles. Un second import ne duplique pas les favoris, liens de playlist ou événements. Les titres sont rapprochés prudemment par identité/empreinte ; les nouveaux titres restent indisponibles jusqu’au prochain scan. Les noms et ordres déjà présents sont conservés ; les éléments manquants sont ajoutés à la suite. Les profils audio sont fusionnés par identifiant, avec une limite de 50 profils.

Limite : 32 Mo par fichier de sauvegarde pour borner la mémoire. Les réglages DataStore sont enregistrés après la transaction Room ; en cas d’erreur de stockage à ce stade, les données musicales peuvent déjà avoir été fusionnées. La restauration est répétable. Une désinstallation efface les données internes : **exporter avant de désinstaller**.

## Compilation et installation

Prérequis gratuits : JDK 17, SDK Android avec plateforme 36 et Build Tools 35, Android Studio ou outils en ligne de commande. Android 8.0/API 26 minimum. Internet sert au téléchargement des dépendances de compilation, jamais au fonctionnement de l’APK.

```bash
git clone https://github.com/raphaelmounirpro-creator/Lecteur-Audio-.git
cd Lecteur-Audio-
```

Ouvrir le dossier dans Android Studio, choisir JDK 17 et synchroniser Gradle. Pour la ligne de commande, définir JAVA_HOME et ANDROID_HOME, ou renseigner sdk.dir dans un local.properties non versionné.

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/test-device.ps1 -Serial emulator-5556
```

Sur Linux/macOS : `bash ./gradlew testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest`. Adapter le numéro de série à `adb devices`. Le script ADB contrôle le résultat du runner, au-delà du seul code de sortie, et conserve le rapport dans `output/qa/instrumentation.txt`.

Sur le PC de développement, `scripts/build.ps1` peut réutiliser les outils Android existants. L’option PowerShell ExecutionPolicy Bypass ne s’applique qu’au processus lancé.

APK debug : `app/build/outputs/apk/debug/app-debug.apk`.

```powershell
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

La variante release active la réduction de code et de ressources et exige les secrets de signature locaux : voir [PRODUCTION.md](docs/PRODUCTION.md). **Une release signée avec une autre clé ne peut pas mettre à jour directement une installation debug.** Sauvegarder avant toute désinstallation.

## Architecture et données

Un module `app`, MVVM avec Repository. `core/model` définit les contrats et règles de recherche/audio ; `data/source` interroge MediaStore ; `data/database` contient Room et ses migrations ; `data/backup` gère le JSON portable. `playback` possède l’unique lecteur et l’égaliseur de session. DataStore conserve les préférences et profils.

Le schéma Room 2 ajoute l’index de recherche, les métadonnées de scan et les humeurs. La migration 1→2 préserve les données existantes et reconstruit l’index. Les schémas sont exportés dans `app/schemas`. Aucune migration destructive de secours.

Une écoute compte une seule fois après 30 secondes réellement jouées, ou la moitié de la durée pour un titre plus court. Les pauses et déplacements dans le morceau n’ajoutent pas de temps. La file est sauvegardée chaque seconde ; une fermeture brutale peut perdre la dernière seconde.

## Permissions et confidentialité

Accès audio selon Android : READ_MEDIA_AUDIO à partir d’Android 13, READ_EXTERNAL_STORAGE jusqu’à Android 12L. Service audio au premier plan, verrou de veille et MODIFY_AUDIO_SETTINGS pour l’égaliseur. Aucun accès général aux fichiers, réseau, contacts, localisation ou microphone. Sauvegardes cloud automatiques désactivées ; l’export reste une action choisie par l’utilisateur.

## Validation et évolutions

Voir [la validation 0.2.0](docs/VALIDATION_0.2.md), [la validation initiale](docs/VALIDATION.md), [la feuille de route](docs/ROADMAP.md) et [les pistes d’amélioration](docs/AMELIORATIONS.md).

Le workflow [Android CI](.github/workflows/android.yml) exécute les tests JVM, Lint et la compilation des APK debug et de tests sur GitHub. Il ne lance pas d’émulateur et ne publie ni APK ni clé. Un résultat local ne vaut pas confirmation d’une CI distante.

Le NAS/OpenSubsonic, le streaming et les téléchargements restent des évolutions futures. L’architecture résout déjà une ressource de lecture par source, sans serveur fictif. Le fonctionnement local restera autonome et gratuit.

## Licences

Code du projet : [MIT](LICENSE). Bibliothèques : [inventaire des licences](docs/RUNTIME_LICENSES.md) et [dépendances](docs/DEPENDENCIES.md). Aucun SDK commercial payant, publicité ou API à crédits. Les textes MIT, Apache et protobuf BSD sont embarqués dans l’APK.
