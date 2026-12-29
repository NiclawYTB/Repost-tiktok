# Import depuis un lien TikTok

1. Valide le lien, puis suit au plus 5 redirections, toutes en HTTPS vers TikTok.
2. Lit la page publique de la vidéo et les données JSON qu'elle contient.
3. Télécharge le fichier depuis un hôte TikTok connu, avec une limite de taille.

Volontairement absent : connexion TikTok, cookies du navigateur, API internes, contournement des vérifications anti-robot et des limites de débit. Si TikTok refuse, l'erreur est affichée et l'utilisateur importe son fichier.

Le fichier lu est celui du lecteur web. L'appli demande de confirmer les droits sur la vidéo avant chaque import.

Adapté de Ultimate Downloader (Apache-2.0), voir [THIRD_PARTY_NOTICES.md](../../THIRD_PARTY_NOTICES.md).

Test : `./gradlew :link-resolver:test`
