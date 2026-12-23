package it.pino.barbiere.ui

import androidx.annotation.DrawableRes
import it.pino.barbiere.R
import it.pino.barbiere.domain.IconaServizio

/** Disegno vettoriale (res/drawable/ic_servizio_*.xml) di ogni icona dei servizi. */
@DrawableRes
fun IconaServizio.disegno(): Int = when (this) {
    IconaServizio.FORBICI -> R.drawable.ic_servizio_forbici
    IconaServizio.RASOIO -> R.drawable.ic_servizio_rasoio
    IconaServizio.FORBICI_RASOIO -> R.drawable.ic_servizio_forbici_rasoio
    IconaServizio.SHAMPOO -> R.drawable.ic_servizio_shampoo
    IconaServizio.SHAMPOO_FORBICI -> R.drawable.ic_servizio_shampoo_forbici
    IconaServizio.COLORE -> R.drawable.ic_servizio_colore
    IconaServizio.PETTINE -> R.drawable.ic_servizio_pettine
    IconaServizio.PHON -> R.drawable.ic_servizio_phon
    IconaServizio.FOGLIA -> R.drawable.ic_servizio_foglia
    IconaServizio.STELLA -> R.drawable.ic_servizio_stella
}
