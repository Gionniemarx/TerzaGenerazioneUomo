# Regole R8 per la versione di produzione.
# kotlinx.serialization include già le proprie regole;
# queste sono una sicurezza in più per i file JSON, che devono restare leggibili
# anche dopo aggiornamenti dell'app (i nomi dei campi non vanno offuscati).

# Classi dei file JSON (config, chiusure, clienti, giorni)
-keep,includedescriptorclasses class it.pino.barbiere.model.** { *; }
-keepclassmembers class it.pino.barbiere.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class it.pino.barbiere.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Messaggi di errore leggibili nei crash
-keepattributes SourceFile,LineNumberTable
