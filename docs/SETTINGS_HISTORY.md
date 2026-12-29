# Module Paramètres & Historique

Intégré dans `:app`.

## Paramètres
- Hashtags ajout/suppression/modification, activation individuelle, normalisation et anti-doublons insensibles à la casse.
- Aperçu basé sur la légende par défaut et les tags actifs; le composeur évite d'ajouter un hashtag déjà présent.
- Légende par défaut et mode d'insertion (dans la légende ou section séparée modifiable).
- Preferences DataStore : thème clair/sombre, préférence d'activation de la bulle, destination d'ouverture, politique d'import, nettoyage des temporaires.
- Réinitialisation avec dialogue de confirmation.
- Le réglage de bulle démarre et arrête le service du module `:overlay`, après l'autorisation Android.
- Le mode d'import et le nettoyage sont des préférences d'intention; aucun traitement de fichier n'est exécuté par cet écran.

## Historique
Room stocke heure epoch, nom du fichier, légende, hashtags, état, erreur et lien publié optionnel.
Statuts enum : PREPARED, SENT_TO_TIKTOK, AWAITING_CONFIRMATION, PUBLISHED, FAILED.
L'UI liste les entrées, affiche les détails, copie une ancienne légende, supprime une entrée ou efface la base avec confirmation. Chaque partage y est ajouté comme « Préparé » ou « Échec ». Aucun faux historique ou succès n'est créé automatiquement.

Exemple :
```kotlin
historyViewModel.record(
    HistoryEntry(
        timestamp = System.currentTimeMillis(),
        videoFileName = draft.fileName,
        caption = caption,
        hashtags = selectedTags.joinToString(" "),
        status = OperationStatus.PREPARED
    )
)
```
Utiliser `updateOutcome` pour les états de progression/échec. `confirmPublished` doit être appelé uniquement après une vraie confirmation TikTok. Aucun mot de passe ni jeton ne doit être enregistré.

## Build & tests
```bash
./gradlew test :app:assembleDebug
```
Les tests JVM couvrent la validation, le dédoublonnage et la composition des hashtags. Room et DataStore n'ont pas encore de tests.
