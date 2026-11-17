# Validation Pulse Music 0.4.0 — 17 novembre 2026

Contrôles locaux de la version 0.4.0 debug : tri des titres et retrait automatique des doublons identiques, sur la base de la 0.3.2. Notes de version : [releases/v0.4.0.md](releases/v0.4.0.md).

## Changements

- **Tri** des listes Titres et Favoris : titre, artiste, album, ajout récent ou durée. Préférence DataStore `track_sort` ; valeur inconnue ou absente → tri par titre. Les albums restent groupés dans l’ordre des disques et des pistes.
- **Doublons** : les lignes de même empreinte SHA-256 forment un groupe. La copie présente la plus anciennement ajoutée (puis l’identifiant MediaStore le plus bas) est gardée ; les autres sont masquées de la bibliothèque, des albums, des artistes, de la recherche, des mix et des candidats de liaison. À chaque analyse, dans la transaction du scan, favoris, entrées de playlist, humeurs et écoutes des copies redondantes passent sur la copie gardée ; une ligne indisponible identique à une copie présente est retirée après transfert. Rien n’est écrit si aucune copie redondante ne porte de données. Aucun fichier audio n’est effacé, aucune permission ni dépendance ajoutée, aucune migration Room (schéma 3 inchangé).

## Contrôles exécutés

| Contrôle | Résultat |
| --- | --- |
| Tests JVM debug (`testDebugUnitTest`) | 51 tests, 0 échec, dont 10 nouveaux (règle des doublons, index, tri) |
| Tests instrumentés sur émulateur Android 11/API 30 | 17 tests, 0 échec, dont `identicalCopiesAreMergedAutomaticallyWithoutLosingUserData` |
| Android Lint debug | 0 erreur, 17 avertissements, tous dans `build.gradle.kts`, le manifeste et le wrapper Gradle (inchangés depuis la 0.3.1) |
| Version de l’APK | 0.4.0, code 6 (`aapt dump badging`) |
| Certificat debug | Identique à la 0.3.0 debug publiée (SHA-256 `82236384…6032a24`, `apksigner`) |
| Mise à jour sur émulateur | APK installé par-dessus l’installation existante du 8 novembre (`install -r`), données conservées (titres indisponibles, journal de diagnostic du 10 novembre) |

Le test instrumenté vérifie sur une base Room réelle : deux copies identiques, données sur la copie masquée et une playlist contenant les deux ; après analyse, favori, playlist (une seule entrée), humeur et écoute sont sur la copie gardée et la copie reste en base. Puis le fichier gardé disparaît : ses données passent sur la copie restante, la ligne indisponible est retirée et rien n’apparaît dans Indisponibles. Une analyse sans changement n’invalide toujours pas la table des titres.

## Contrôle manuel sur émulateur

Fichiers WAV de test indexés par MediaStore, empreintes réelles :

- copie de `Cafe noir.wav` en `Cafe noir (1).wav` (titre MediaStore différent, contenu identique) : après « Actualiser la musique », la copie n’apparaît ni dans les titres (tri « Ajout récent », où elle serait en tête) ni dans la recherche « cafe » ; Paramètres affiche « 1 doublon retiré de la bibliothèque… ». Copie supprimée ensuite ;
- menu « Trier » : coche sur le choix courant, libellé « Trier : Durée » conservé après arrêt forcé et relance de l’application ; tri remis sur « Titre » ensuite ;
- version fusionnée 0.4.0 : onglet Égaliseur, Précédent du mini-lecteur et bouton « Trier » affichés ensemble sur un écran 432 × 936 px.

Les fichiers de test ont presque tous la même durée et la même date d’ajout : l’ordre visible ne change pas d’un tri à l’autre sur cet émulateur. L’ordre de chaque tri est vérifié par les tests JVM.

## Signature et mise à jour

L’APK 0.4.0 debug est signé avec la clé debug des versions 0.1.0 à 0.3.0. Les APK 0.3.1 et 0.3.2 ont été signés sur un autre poste avec une autre clé debug : **une installation 0.3.1 ou 0.3.2 ne peut pas être mise à jour directement**. Procédure : Paramètres → Tout sauvegarder, vérifier le fichier, désinstaller, installer la 0.4.0, importer la sauvegarde puis actualiser la musique. Aucun APK signé avec la clé de production n’est fourni pour la 0.4.0.

## Non vérifié

- Téléphone réel, Android 13/15/16, Bluetooth, casque, appels, restrictions de batterie constructeur et TalkBack complet.
- Bibliothèque réelle comportant de nombreux doublons ; durée de la fusion sur une très grande bibliothèque.
