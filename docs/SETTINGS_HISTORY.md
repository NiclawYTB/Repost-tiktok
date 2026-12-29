# Module Paramètres & Historique

Implémenté sur la branche `feature/settings-history`.

## Paramètres
- Hashtags ajout/suppression/modification, activation individuelle, normalisation et anti-doublons insensibles à la casse.
- Aperçu d'une légende avec les tags activés; le composeur évite d'ajouter un hashtag déjà présent dans la légende.
- Préférences persistées avec Preferences DataStore : thème sombre, switch d'activation souhaitée de la bulle, destination d'ouverture, politique d'import et nettoyage des temporaires.
- Réinitialisation avec dialogue de confirmation.
- Le réglage de bulle ne démarre/arrête pas de service : l'agent overlay doit observer la préférence et gérer les permissions Android.

## Historique
Room stocke heure epoch, nom du fichier, légende, hashtags, état, erreur et lien publié optionnel.
Statuts enum : PREPARED, SENT_TO_TIKTOK, AWAITING_CONFIRMATION, PUBLISHED, FAILED.
L'UI liste les entrées, affiche les détails, copie une ancienne légende, supprime une entrée ou efface la base avec confirmation. La liste reste vide jusqu'à ce qu'un module de traitement appelle HistoryRepository.record(...). Aucun faux historique ou succès n'est créé automatiquement.

Exemple d'enregistrement après préparation :
```kotlin
historyRepository.record(
    HistoryEntry(
        timestamp = System.currentTimeMillis(),
        videoFileName = draft.fileName,
        caption = caption,
        hashtags = selectedTags.joinToString(" "),
        status = OperationStatus.PREPARED
    )
)
```
Mettre le statut à PUBLISHED uniquement à réception d'une confirmation réelle du fournisseur de publication. Ne pas mettre de tokens ni de mots de passe dans HistoryEntry.

## Build & tests
Depuis la racine du dépôt, avec JDK 17 et Android SDK 35 configuré :
```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```
Un wrapper Gradle n'est pas encore inclus; générer/ajouter le wrapper dans Android Studio ou avec `gradle wrapper` avant la commande. Les tests JVM couvrent le composeur de hashtags. Les tests de persistance Room/DataStore et l'exécution Android doivent encore être faits sur un environnement équipé du SDK.

## Limites d'intégration
Le dépôt initial était vide de projet Android; ce commit introduit une base applicative minimale pour permettre le développement et l'intégration. L'écran principal, la bulle et l'import/traitement média restent hors de ce module. Le thème est défini en dark palette pour ce shell; l'option darkTheme est persistée et doit être consommée par le thème global lors de l'intégration.
