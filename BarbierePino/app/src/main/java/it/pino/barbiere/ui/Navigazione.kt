package it.pino.barbiere.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import it.pino.barbiere.BarbiereApp
import it.pino.barbiere.domain.Turno
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import it.pino.barbiere.R
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

/** [icona] Material oppure [disegno] (drawable dell'app). */
private data class Voce(val rotta: String, val etichetta: String, val icona: ImageVector? = null, val disegno: Int = 0)

private val voci = listOf(
    Voce("prenota", "Prenota", Icons.Default.DateRange),
    Voce("adesso", "Adesso", disegno = R.drawable.ic_adesso),
    Voce("agenda", "Agenda", Icons.AutoMirrored.Filled.List),
    Voce("clienti", "Clienti", Icons.Default.Person),
    Voce("admin", "Admin", Icons.Default.Settings),
)

@Composable
fun Navigazione() {
    val nav = rememberNavController()
    val corrente by nav.currentBackStackEntryAsState()
    val app = LocalContext.current.applicationContext as BarbiereApp
    val apertura by app.apertura.collectAsState()
    var turnoPromemoria by remember { mutableStateOf<Turno?>(null) }
    // notifica dei promemoria o pulsante in Agenda/Admin: apre la schermata richiesta
    LaunchedEffect(apertura) {
        val (rotta, turno) = apertura ?: return@LaunchedEffect
        turnoPromemoria = turno
        nav.navigate(rotta) { launchSingleTop = true }
        app.apertura.value = null
    }
    Scaffold(
        bottomBar = {
            NavigationBar {
                voci.forEach { voce ->
                    NavigationBarItem(
                        selected = corrente?.destination?.route == voce.rotta,
                        onClick = {
                            nav.navigate(voce.rotta) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            if (voce.icona != null) Icon(voce.icona, contentDescription = null)
                            else Icon(painterResource(voce.disegno), contentDescription = null)
                        },
                        // la barra ha altezza fissa: etichetta su una riga, carattere poco ingrandito
                        label = {
                            ScalaTestoMassima(1.15f) {
                                Text(voce.etichetta, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
                            }
                        },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = "prenota", modifier = Modifier.padding(padding)) {
            composable("prenota") { SchermataPrenota() }
            composable("adesso") { SchermataAdesso() }
            composable("agenda") { SchermataAgenda() }
            composable("clienti") { SchermataClienti() }
            composable("admin") { SchermataAdmin() }
            composable("promemoria") { SchermataPromemoria(turnoPromemoria) }
        }
    }
}
