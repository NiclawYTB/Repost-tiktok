# Composants tiers

## Ultimate Downloader (Archimetrix)
- Source : https://github.com/Archimetrix/Ultimate-Downloader
- Licence : Apache-2.0, copie dans [licenses/Ultimate-Downloader-APACHE-2.0.txt](licenses/Ultimate-Downloader-APACHE-2.0.txt)
- Utilisé dans `modules/link-resolver` : la lecture des données de la page TikTok et le choix de la meilleure qualité sont adaptés de `resolvers.js`.
- Modifications : réécrit en Kotlin, limité aux vidéos TikTok publiques. L'API interne et la reprise de session du navigateur ne sont pas reprises. Contrôle des hôtes, des redirections et des tailles ajouté.
