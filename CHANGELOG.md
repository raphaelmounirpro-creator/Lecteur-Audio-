# Journal des versions

## 0.1.0 — 8 novembre 2026

Première version de développement de Pulse Music.

- Bibliothèque locale MediaStore avec métadonnées, pochettes, albums et artistes.
- Lecture Media3 dans un service indépendant des écrans, mini-lecteur et lecteur complet.
- File d'attente modifiable, aléatoire, répétition et restauration en pause.
- Favoris, playlists, historique et statistiques persistants avec Room.
- Recherche réactive par titre, artiste et album.
- Identités internes et conservation des références des fichiers indisponibles.
- Interface sombre en français et contrôle visuel à 130 % de taille de texte.
- Neuf tests JVM et quatre tests Android réussis localement sur émulateur Android 11 ; détails dans `docs/VALIDATION.md`.
- Documentation illustrée, inventaire des licences et workflow GitHub de compilation/tests JVM.

Cette version ne comprend pas de NAS, de streaming ou de téléchargement réseau. Les essais sur téléphone, Bluetooth et Android récent restent à effectuer. Aucune release de production n'est publiée.
