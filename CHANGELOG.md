# Journal des versions

## 0.2.0 — 9 novembre 2026

- Refonte bleu/violet et surfaces translucides d’après la référence fournie, lecteur circulaire, navigation adaptative et collection de vinyles.
- Recherche normalisée FTS4, scan incrémental des empreintes, diagnostic des fichiers illisibles, cache de pochettes borné et repli sur l’image intégrée.
- Sauvegarde JSON complète ou de playlists seules ; import validé et fusion sans suppression des données existantes.
- Égaliseur basses/médiums/aigus et profils persistants avec signalement des capacités matérielles.
- Mix locaux Calme, Énergie, Concentration et Entraînement, classés manuellement et sauvegardés.
- Migration Room 1→2 et tests sur 10 000 titres, restauration et fichiers corrompus.
- Licence MIT, clé de production locale protégée par Windows, contrôle du certificat et scripts de compilation/récupération.

Voir `docs/VALIDATION_0.2.md` pour les contrôles effectués et leurs limites. Le propriétaire doit sauvegarder la clé de récupération avant une diffusion durable.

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
