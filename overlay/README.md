# Bulle flottante (`:overlay`)

- Service de premier plan (`specialUse`), démarré par l'interrupteur « Bulle flottante » des réglages une fois la superposition autorisée.
- Bulle déplaçable, position mémorisée. Un appui ouvre le panneau ; Retour, « Fermer » ou un appui à l'extérieur le ferme.
- « Continuer » valide le lien avec `:url-validator` puis ouvre l'activité principale avec `ACTION_PREPARE_LINK` et `EXTRA_TIKTOK_URL`.
- « Masquer » dans la notification arrête la bulle jusqu'à la prochaine ouverture de l'appli.

À vérifier sur un vrai téléphone : rotation, multi-fenêtre, clavier dans le panneau. Pour le Play Store, le type `specialUse` doit être justifié à la soumission.
