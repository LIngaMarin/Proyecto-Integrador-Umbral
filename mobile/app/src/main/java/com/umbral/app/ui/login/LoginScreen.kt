package com.umbral.app.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.sp
import com.umbral.app.R
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.umbral.app.domain.CuentaDemo
import com.umbral.app.domain.Rol
import com.umbral.app.ui.common.ImagenCampus
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import com.umbral.app.ui.theme.Luz
import com.umbral.app.ui.theme.Tinta

@Composable
fun LoginScreen(vm: LoginViewModel = viewModel(factory = LoginViewModel.Factory)) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    LoginContenido(
        estado = estado,
        cuentasDemo = vm.cuentasDemo,
        onCorreo = vm::cambiarCorreo,
        onClave = vm::cambiarClave,
        onIngresar = vm::ingresar,
        onCuentaDemo = vm::entrarComo,
        onCerrarError = vm::cerrarError,
    )
}

/** Pantalla sin ViewModel (solo recibe estado y eventos): se puede probar con createComposeRule. */
@Composable
fun LoginContenido(
    estado: LoginUiState,
    cuentasDemo: List<CuentaDemo>,
    onCorreo: (String) -> Unit,
    onClave: (String) -> Unit,
    onIngresar: () -> Unit,
    onCuentaDemo: (CuentaDemo) -> Unit,
    onCerrarError: () -> Unit = {},
) {
    estado.error?.let { error ->
        AlertDialog(onDismissRequest = onCerrarError,
            title = { Text("No pudimos iniciar sesión") }, text = { Text(error) },
            confirmButton = { TextButton(onClick = onCerrarError) { Text("Entendido") } })
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Tinta)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.Center,
    ) {
      ImagenCampus(Modifier.matchParentSize())
      Box(Modifier.matchParentSize().background(Brush.verticalGradient(
          listOf(Tinta.copy(alpha = .72f), Tinta.copy(alpha = .96f))
      )))
      Column(
          Modifier.widthIn(max = 460.dp).fillMaxWidth()
              .verticalScroll(rememberScrollState()).padding(22.dp),
      ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        ) {
          Column(
              Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Tinta, Color(0xFF283E63)))).padding(22.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
          ) {
              Box(Modifier.size(68.dp).background(Tinta, CircleShape), contentAlignment = Alignment.Center) {
                  Image(painterResource(R.drawable.umbral_portal), contentDescription = null)
              }
              Spacer(Modifier.height(8.dp))
              Text("UMBRAL", fontWeight = FontWeight.ExtraBold, letterSpacing = 3.sp,
                  style = MaterialTheme.typography.headlineMedium, color = Color.White)
              Text("Campus académico", style = MaterialTheme.typography.labelLarge, color = Luz)
          }
          Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Ingresa a tu cuenta", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Acceso para alumnos y docentes.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                value = estado.correo,
                onValueChange = onCorreo,
                label = { Text("Correo") },
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                enabled = !estado.cargando,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().testTag("campoCorreo"),
            )
            OutlinedTextField(
                value = estado.clave,
                onValueChange = onClave,
                label = { Text("Contraseña") },
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                enabled = !estado.cargando,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (estado.puedeIngresar) onIngresar() }),
                modifier = Modifier.fillMaxWidth().testTag("campoClave"),
            )
            Button(
                onClick = onIngresar,
                enabled = estado.puedeIngresar,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("botonIngresar"),
            ) {
                if (estado.cargando) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text("Ingresar")
                }
            }
          }
        }

        if (cuentasDemo.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Text(
                "Modo demostración · entra rápido",
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                cuentasDemo.forEach { c -> TarjetaPerfil(c, habilitada = !estado.cargando) { onCuentaDemo(c) } }
            }
        }
      }
    }
}

@Composable
private fun TarjetaPerfil(cuenta: CuentaDemo, habilitada: Boolean, onClick: () -> Unit) {
    val usuario = cuenta.usuario
    Card(
        modifier = Modifier.fillMaxWidth().clickable(enabled = habilitada, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier.size(44.dp).background(colorDe(usuario.rol), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(usuario.nombre.take(1), color = Color.White, fontWeight = FontWeight.Bold)
            }
            Column {
                Text("Entrar como ${usuario.rol.titulo.lowercase()}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "${usuario.nombre} · ${cuenta.correo}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun colorDe(rol: Rol): Color = when (rol) {
    Rol.ALUMNO -> Color(0xFFCF3B18)
    Rol.DOCENTE -> Color(0xFF0E8F7A)
    Rol.APODERADO, Rol.ADMIN, Rol.COORDINADOR -> Color(0xFF101B3B)
}
