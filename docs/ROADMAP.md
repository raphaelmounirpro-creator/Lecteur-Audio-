# Feuille de route Pulse Music

## 1. Confirmer le comportement sur téléphone

Tester un appareil réel et Android 13 puis Android 15/16 : permissions, écran verrouillé, notification, commandes Bluetooth, débranchement du casque, appels et économie d'énergie. Conserver un compte rendu par appareil ; corriger les différences avant une release destinée à un usage régulier.

## 2. Renforcer la bibliothèque locale

Mesurer scan, calcul d'empreintes et recherche sur une collection volumineuse. Améliorer la normalisation des accents et ajouter un index plein texte si les mesures le justifient. Tester les pochettes et métadonnées variées, les fichiers corrompus et les remplacements de fichiers.

Critère de réussite : favoris et playlists conservés après réindexation, interface réactive, erreurs récupérables sans perte de données.

## 3. Consolider l'expérience et les sauvegardes

Vérifier TalkBack, grands caractères, paysage et tablettes. Prévoir export/import des playlists et sauvegarde manuelle des données. Définir la licence du code du projet et la stratégie de signature avant une diffusion de production.

## 4. Ajouter le NAS personnel

Brancher une source OpenSubsonic, par exemple avec Navidrome auto-hébergé. Ajouter le routage des sources, la pagination, une gestion explicite des disponibilités et le stockage sécurisé des identifiants. Réutiliser les écrans et le lecteur existants.

Critère de réussite : lecture depuis le NAS avec erreurs réseau explicites ; fonctionnement local toujours possible sans compte distant.

## 5. Ajouter les téléchargements hors ligne

Télécharger morceaux et albums, reprendre une interruption, suivre l'espace disponible et permettre la suppression du cache. Résoudre la ressource locale téléchargée avant une URL distante quand elle existe.

Toutes ces étapes restent soumises à la règle permanente **100 % gratuit** : aucun service payant indispensable, aucune publicité, aucun achat intégré et aucune collecte de données personnelles.
