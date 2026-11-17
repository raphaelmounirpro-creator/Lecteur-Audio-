# Pistes d’amélioration

Le NAS/OpenSubsonic est **reporté** : aucune évolution réseau n’est prévue pour le moment. Les priorités ci-dessous restent locales, hors ligne et gratuites.

## Version 0.3.0 — corrections issues de l’analyse du code

Statut : **réalisé dans la version 0.3.0**, sauf mention contraire. Les contrôles exécutés figurent dans [VALIDATION_0.3.md](VALIDATION_0.3.md).

### Égaliseur (signalé « ne fonctionne pas » en 0.2.0)

- **Cause constatée** : l’effet Android était bien attaché à la session de lecture, mais restait désactivé. L’égaliseur est éteint par défaut et déplacer un curseur ou appliquer un profil ne l’allumait pas : les réglages étaient enregistrés sans être entendus.
- **Corrigé** : déplacer un curseur ou appliquer un profil active l’égaliseur ; l’écran indique s’il est réellement actif sur la lecture et affiche les bandes de l’appareil avec le gain appliqué. Nouvelle tentative d’attache au démarrage de la lecture si l’appareil a refusé l’effet, et réapplication des réglages quand un autre effet rend le contrôle. Vérifié par AudioFlinger (`Enabled y`) et par un test instrumenté qui relit le gain de chaque bande.

### Performances

- **Recompositions limitées** : la position de lecture est publiée séparément de l’état du lecteur, la file n’est reconstruite qu’au changement de la timeline, les favoris sont un ensemble et les regroupements (albums, artistes, écoutes récentes) sont calculés hors de l’interface. Critère : aucun écran de bibliothèque ne se recompose à chaque tic de position.
- **Persistance de la file économe** : la file complète est enregistrée seulement lorsqu’elle change ; l’index et la position toutes les 10 secondes pendant la lecture, ainsi qu’à la pause, au changement de titre et à l’arrêt du service. Critère : plus d’écriture de la file entière chaque seconde.
- **Pochettes en parallèle** : suppression du verrou global, parallélisme borné, `loadThumbnail` sur Android 10+, aucun rechargement lié à la connexion du lecteur, aucun échec mémorisé quand l’autorisation manque.
- **Analyse sans écriture inutile** : au retour dans l’application, l’analyse est sautée si la version et les générations MediaStore n’ont pas changé (Android 11+). Sinon, seules les lignes modifiées sont écrites. Critère : une actualisation sans changement n’invalide pas la table des titres.
- **Progression de l’analyse** : compteur « titres analysés / total » pendant le calcul des empreintes.

### Ergonomie

- **Ordre des albums** : numéro de disque, numéro de piste, artiste d’album, année et date d’ajout lus depuis MediaStore (migration Room 2→3 non destructive). Une compilation reste un seul album ; un double album se lit dans l’ordre.
- **Retour Android** : depuis un album ou un artiste ouvert, Retour revient à la liste de la bibliothèque.
- **File d’attente** : toucher un titre de la file le lit ; titre et artiste affichés.
- **Précédent** : redémarre le titre après quelques secondes de lecture, sinon passe au titre précédent.
- **Icônes explicites** : cœur vide/plein pour les favoris et icône de liste musicale pour les playlists.
- **Permission refusée** : bouton vers les réglages Android de l’application lorsque la demande ne peut plus s’afficher.
- **Accueil utile** : carte « Reprendre l’écoute » ou « Lecture aléatoire » au lieu du premier titre alphabétique ; section « Ajouts récents » basée sur la date d’ajout réelle.
- **Tout lire / Aléatoire** : sur les titres, albums, artistes, favoris et playlists.
- **Pluriels** : « 1 écoute », « 2 écoutes », « 1 titre »…
- **Titres indisponibles** : masqués des listes principales, regroupés dans un filtre dédié.

### Données et identités

- **Relier manuellement un titre indisponible** : candidats limités au même titre, au même artiste et à une durée proche (±2 s), puis confirmation explicite. Favoris, playlists, humeurs et écoutes sont transférés. Jamais de rapprochement automatique sur le titre.
- **Retirer les titres indisponibles** : action unitaire ou groupée, toujours confirmée, avec invitation à sauvegarder auparavant.
- **Journal de diagnostic local** : erreurs techniques horodatées (type d’erreur, code, zone), sans titre, chemin ni URI. Limité en taille, exportable avec le sélecteur de documents et effaçable.

### Écoute

- **Reprise après erreur de lecture** : « Réessayer » ou « Passer le titre », sans toucher aux favoris ni aux références.
- **Minuterie de sommeil** : arrêt après 15, 30, 45 ou 60 minutes, ou à la fin du titre ; visible et annulable dans le lecteur ; gérée par le service pour fonctionner écran verrouillé.

### Qualité du code

- Écrans séparés par fonctionnalité (`feature/home`, `library`, `search`, `playlists`, `player`, `statistics`, `settings`), réglages dans un ViewModel dédié, code reformaté.
- Humeurs dans une énumération unique ; vérification d’humeur par requête `EXISTS`.
- Suppression groupée de l’index de recherche lors des changements de métadonnées.

### Tests et CI

- Tests JVM : numérotation disque/piste, regroupement des albums, pluriels, règle de candidats à la liaison, plan d’écriture de l’analyse, humeurs, messages d’erreur de lecture, minuterie.
- Tests Android : migration 2→3, actualisation sans écriture, liaison et retrait des titres indisponibles, minuterie de sommeil.
- Dependabot (gratuit) pour Gradle et GitHub Actions ; workflow manuel d’exécution des tests sur émulateur. Sur un dépôt privé, il consomme le quota gratuit de minutes GitHub Actions : il n’est donc pas lancé à chaque envoi.
- **Non réalisé** : analyse de style ktlint/detekt. Son ajout demande de télécharger un nouveau plugin Gradle et de traiter ses premiers signalements ; il reste à planifier.

## Pistes suivantes

### Fiabilité sur téléphone

- **Matrice matérielle audio** : vérifier Android 13 et Android 15/16, Bluetooth, appels, casque et restrictions de batterie. Critère : aucune interruption inattendue, erreurs compréhensibles et commandes système cohérentes. L’émulateur ne remplace pas ces essais.
- **Observation MediaStore en direct** : proposer une actualisation lorsque des fichiers changent pendant que l’application est ouverte. Garder l’analyse complète pour les remplacements que les métadonnées ne permettent pas de détecter.

### Organisation musicale

- **Import/export M3U8** en complément des sauvegardes JSON : prévisualiser les rapprochements, garder les titres manquants et refuser les correspondances ambiguës. Ne jamais déduire une identité du seul titre.
- **Règles de mix explicables** : compléter le classement manuel des humeurs par des règles locales choisies par l’utilisateur, comme durée, artiste, favoris et dernière écoute. Une éventuelle analyse de tempo doit être locale, facultative, mesurée et corrigeable ; ne pas présenter une estimation comme une émotion certaine.
- **Filtres de collection** : dossiers à exclure et durée minimum facultative (le choix du tri des titres existe depuis la version suivant la 0.3.0). Ne jamais supprimer les fichiers depuis un simple filtre.
- **Doublons probables** : proposer, avec confirmation, les fichiers de même titre, même artiste et durée proche mais de contenu différent (MP3 et FLAC). Seuls les fichiers identiques sont regroupés automatiquement aujourd’hui.
- **Empreinte du flux audio** : calculer l’empreinte sans les blocs de tags (ID3, métadonnées FLAC) pour qu’une modification de tags conserve l’identité. Nécessite une version d’empreinte et une migration qui garde les anciennes valeurs.
- **Textes dans les ressources Android** : déplacer les libellés dans `strings.xml` si une traduction devient nécessaire. L’interface reste en français pour le moment.

### Confort d’écoute

- **Égaliseur plus précis** : les fréquences réelles de l’appareil sont affichées depuis la 0.3.0 ; restent un réglage par bande, une préamplification négative pour réduire le risque de saturation et des essais selon les sorties audio (haut-parleur, casque, Bluetooth).
- **Continuité entre albums** : vérifier la lecture sans interruption et les métadonnées de gain lorsqu’elles existent. Ajouter une normalisation uniquement avec une stratégie locale documentée et des mesures audio ; ne pas inventer une valeur de gain.
- **Actions dans la notification** : favori et lecture aléatoire depuis la notification média.

## Évolution NAS — reportée

OpenSubsonic/Navidrome, stockage sécurisé des identifiants, pagination distante et téléchargements reprenables restent envisagés plus tard. La bibliothèque locale doit rester autonome et toute solution gratuite pour le fonctionnement prévu.

Sources techniques : [MediaStore](https://developer.android.com/training/data-storage/shared/media), [lecture en arrière-plan Media3](https://developer.android.com/media/media3/session/background-playback), [effet Equalizer Android](https://developer.android.com/reference/android/media/audiofx/Equalizer), [accessibilité Compose](https://developer.android.com/develop/ui/compose/accessibility).
