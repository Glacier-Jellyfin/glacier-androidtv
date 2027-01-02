# Changelog (Français)

This file holds the French release notes, shown in the app when its language is French.
Every version section mirrors the one in [CHANGELOG.md](CHANGELOG.md), with
these subsections in this order: `### Nouveautés`, `### Améliorations`,
`### Corrections`, `### Problèmes connus`. Versions before 0.13.0 exist
only in English.

## [Unreleased]

## [0.16.0] - 2027-01-02

### Nouveautés
- Vos demandes Seerr au même endroit : la nouvelle page « Demandes » montre ce qui est en cours, disponible ou refusé, et vous pouvez y retirer une demande, ou sur la page du titre. Réglages › Demandes affiche aussi celles en attente d’approbation sur l’écran d’accueil et dans la recherche

### Améliorations
- Les sous-titres peuvent désormais être décalés jusqu’à 10 minutes dans les deux sens, et maintenir la touche permet d’y arriver plus vite. Les sous-titres contenus dans le fichier vidéo ne peuvent être affichés qu’environ 2 minutes plus tôt au maximum et, s’ils sont retardés, ils manquent pendant cette même durée après un démarrage ou un saut

### Corrections
- Les films avec plusieurs pistes audio ou de sous-titres de formats différents lisent désormais la piste choisie
- Avancer pendant une courte coupure réseau n’arrête plus la lecture avec une erreur
- « Réessayer » après une erreur de lecture reprend désormais là où la lecture s’est arrêtée
- OK sur « Réessayer » après une erreur de lecture fonctionne désormais dès la première pression
- La recherche vocale reprend désormais d’elle-même ce que vous dites. Glacier écoute lui-même au lieu d’utiliser la fenêtre de Google, il demande donc une fois le micro

## [0.15.1] - 2026-12-25

### Corrections
- La lecture ne se fige plus quand un ampli ou un téléviseur cesse d’accepter le son en bitstream. Glacier décode alors le son lui-même (#74)
- Le DTS-HD en 96 ou 192 kHz ne se fige plus au bout d’un instant quand il est envoyé à l’ampli en bitstream (#74)

## [0.15.0] - 2026-12-23

### Nouveautés
- La recherche a son propre bouton pour la recherche vocale. Il apparaît sur les téléviseurs dotés de la reconnaissance vocale, pas sur Fire TV
- Glacier demande si vous regardez toujours après 3 épisodes ou 90 minutes sans appuyer sur une touche. Vous pouvez le modifier ou le désactiver dans Réglages › Lecture
- Les films et les épisodes peuvent être ajoutés à des playlists depuis leur page, puis retirés depuis la page de la playlist

### Corrections
- Glacier ne plante plus au démarrage lorsque le serveur fournit deux fois le même titre (#68)
- Quand vous retirez un titre d’une playlist, le focus passe au suivant au lieu de remonter en haut de la page

## [0.14.0] - 2026-12-17

### Nouveautés
- Glacier parle maintenant polonais, chinois (simplifié), hongrois et roumain

### Corrections
- Les réglages affichent de nouveau la version actuelle du serveur au lieu de celle enregistrée à la connexion
- Une touche encore enfoncée au début de l’épisode suivant n’avance plus dans le nouvel épisode
- Droite sur la dernière carte d’une rangée y reste au lieu de sauter dans la barre de navigation
- Bas depuis la distribution sur une page de détails mène directement à la rangée suivante

## [0.13.0] - 2026-12-10

### Nouveautés
- Continuer à regarder sur l’accueil peut afficher des images d’épisodes au lieu de celles de la série. Activez-le dans Réglages › Accueil › Images des épisodes (#60)
- Glacier parle maintenant français, néerlandais, portugais et italien

### Corrections
- L’aperçu lors de la recherche dans le lecteur affiche de nouveau la bonne image au lieu d’un extrait sur plusieurs images
- Les vidéos dans des fichiers MKV avec des pistes compressées en zlib se lisent de nouveau au lieu d’échouer aussitôt (#65)
- Un échec de lecture n’abaisse plus la qualité du prochain démarrage (#65)
- Un titre sur deux lignes dans la mise en avant ne pousse plus l’étiquette « Continuer à regarder » dans la barre de navigation. La description affiche alors deux lignes
