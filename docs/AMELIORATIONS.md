# Pistes d’amélioration après la version 0.2.0

## Priorité 1 — Fiabilité sur téléphone

- **Matrice matérielle audio** : vérifier Android 13 et Android 15/16, Bluetooth, appels, casque et restrictions de batterie. Critère : aucune interruption inattendue, erreurs compréhensibles et commandes système cohérentes. L’émulateur ne remplace pas ces essais.
- **Analyse incrémentale observée** : écouter les changements MediaStore pour proposer une actualisation ciblée plutôt qu’une analyse à chaque retour dans l’application. Garder l’analyse complète pour les remplacements que les métadonnées ne permettent pas de détecter.
- **File avec récupération d’erreurs** : proposer « Passer le titre » et « Réessayer » lorsqu’un décodeur rencontre une erreur au milieu d’un fichier, sans supprimer ses favoris ou références.

## Priorité 2 — Organisation musicale

- **Tri des albums fidèle** : ajouter artiste d’album, numéro de disque et numéro de piste. Critère : une compilation multi-artistes reste un seul album et un double album se lit dans le bon ordre.
- **Import/export M3U8** en complément des sauvegardes JSON : prévisualiser les rapprochements, garder les titres manquants et refuser les correspondances ambiguës. Ne jamais déduire une identité du seul titre.
- **Règles de mix explicables** : compléter le classement manuel des humeurs par des règles locales choisies par l’utilisateur, comme durée, artiste, favoris et dernière écoute. Une éventuelle analyse de tempo doit être locale, facultative, mesurée et corrigeable ; ne pas présenter une estimation comme une émotion certaine.
- **Filtres de collection** : dossiers à exclure, durée minimum facultative, choix du tri et accès rapide aux morceaux indisponibles. Ne jamais supprimer les fichiers depuis un simple filtre.

## Priorité 3 — Confort d’écoute

- **Minuterie de sommeil** : arrêt après une durée ou à la fin du titre, visible dans le lecteur et annulable. Tester lorsque l’écran est verrouillé.
- **Égaliseur plus précis** : afficher les fréquences réellement fournies par l’appareil, proposer une préamplification négative pour réduire le risque de saturation et tester les effets selon les sorties audio.
- **Continuité entre albums** : vérifier la lecture sans interruption et les métadonnées de gain lorsqu’elles existent. Ajouter une normalisation uniquement avec une stratégie locale documentée et des mesures audio ; ne pas inventer une valeur de gain.

## Priorité 4 — Évolution NAS

Ajouter une source OpenSubsonic/Navidrome, le stockage sécurisé des identifiants, la pagination distante, puis les téléchargements reprenables. Garder la bibliothèque locale autonome et les mêmes écrans. Toute solution doit rester gratuite pour le fonctionnement prévu.

Sources techniques à consulter pour ces travaux : [MediaStore](https://developer.android.com/training/data-storage/shared/media), [lecture en arrière-plan Media3](https://developer.android.com/media/media3/session/background-playback), [effet Equalizer Android](https://developer.android.com/reference/android/media/audiofx/Equalizer), [accessibilité Compose](https://developer.android.com/develop/ui/compose/accessibility).
