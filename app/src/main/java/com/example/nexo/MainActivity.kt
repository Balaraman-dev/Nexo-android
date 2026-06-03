package com.example.nexo

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Vibrator
import android.os.VibrationEffect
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.nexo.bluetooth.BluetoothService
import com.example.nexo.bluetooth.ConnectionState
import com.example.nexo.ui.theme.BackgroundDark
import com.example.nexo.ui.theme.ButtonColor
import com.example.nexo.ui.theme.NexoTheme
import com.example.nexo.ui.theme.TextWhite

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: MainViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val bluetoothManager = getSystemService(BluetoothManager::class.java)
        val bluetoothAdapter = bluetoothManager?.adapter
        val bluetoothService = BluetoothService(bluetoothAdapter)
        viewModel = MainViewModel(bluetoothService)

        setContent {
            NexoTheme {
                BluetoothControlPanel(viewModel)
            }
        }
    }
}

@Composable
fun BluetoothControlPanel(viewModel: MainViewModel) {
    val context = LocalContext.current
    val connectionState by viewModel.connectionState.collectAsState()
    val connectedDeviceName by viewModel.connectedDeviceName.collectAsState()
    val selectedWeight by viewModel.selectedWeight.collectAsState()
    val transmissionStatus by viewModel.transmissionStatus.collectAsState()

    val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    } else {
        arrayOf(
            Manifest.permission.BLUETOOTH,
            Manifest.permission.BLUETOOTH_ADMIN,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val allGranted = perms.values.all { it }
        if (!allGranted) {
            Toast.makeText(context, "Permissions required for Bluetooth", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        val missingPermissions = permissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missingPermissions.isNotEmpty()) {
            launcher.launch(permissions)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = BackgroundDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 48.dp, start = 16.dp, end = 16.dp, bottom = 16.dp)
        ) {
            // Header
            Text(
                text = "NEXO",
                color = TextWhite,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            
            val statusIcon = when (connectionState) {
                ConnectionState.CONNECTED -> "🟢"
                ConnectionState.CONNECTING -> "🟡"
                else -> "🔴"
            }
            Text(
                text = "$statusIcon ${if (connectionState == ConnectionState.CONNECTING) "Waiting..." else connectedDeviceName ?: "Disconnected"}",
                color = Color.Gray,
                fontSize = 14.sp
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Weight Grid
            val weights = listOf(
                "0", "0.5", "1", "1.5", "2",
                "2.5", "3", "3.5", "4",
                "4.5", "5", "6", "7",
                "8", "9", "10", "11",
                "12", "13", "14", "15",
                "16", "17", "18", "19",
                "20", "25", "30", "35",
                "40", "45", "50", "55",
                "60", "65", "70", "75",
                "80"
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(weights) { weight ->
                    WeightButton(
                        weight = weight,
                        isSelected = selectedWeight == weight,
                        onClick = {
                            viewModel.selectWeight(weight)
                            vibrate(context)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Footer Section
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "${selectedWeight ?: "--"} KG",
                    color = TextWhite,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = transmissionStatus ?: "",
                    color = if (transmissionStatus?.contains("Success") == true) Color.Green else Color.Red,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun WeightButton(weight: String, isSelected: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .height(65.dp) // Reduced height
            .fillMaxWidth(),
        shape = RoundedCornerShape(20.dp), // Slightly adjusted radius
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isSelected) Color.White else ButtonColor,
            contentColor = if (isSelected) ButtonColor else TextWhite
        ),
        contentPadding = PaddingValues(0.dp)
    ) {
        Text(
            text = weight,
            fontSize = 16.sp, // Reduced font size
            fontWeight = FontWeight.Bold
        )
    }
}

fun vibrate(context: Context) {
    val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrator.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
    } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(50)
    }
}

@Preview(showBackground = true)
@Composable
fun BluetoothControlPanelPreview() {
    val bluetoothService = BluetoothService(null)
    val viewModel = MainViewModel(bluetoothService)
    NexoTheme {
        BluetoothControlPanel(viewModel = viewModel)
    }
}
