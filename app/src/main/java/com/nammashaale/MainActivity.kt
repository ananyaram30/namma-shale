package com.nammashaale

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nammashaale.ui.theme.Emerald500
import com.nammashaale.ui.theme.Amber500
import com.nammashaale.ui.theme.Rose500
import com.nammashaale.ui.theme.NammaShaaleTheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.text.font.FontStyle
import java.util.Calendar
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.collectAsState
import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

// Necessary Firebase Imports
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.analytics.FirebaseAnalytics

class MainActivity : ComponentActivity() {
    private val cameraPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted ->
            if (isGranted) {
                // Permission granted
            }
        }

    private lateinit var firebaseAnalytics: FirebaseAnalytics

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        if (
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            cameraPermissionLauncher.launch(
                Manifest.permission.CAMERA
            )
        }

        setContent {
            NammaShaaleTheme {
                NammaShaaleApp()
            }
        }
    }
}

@Entity(tableName = "assets")
data class Asset(
    @PrimaryKey val serial: String = "",
    val name: String = "",
    val category: String = "",
    val status: String = "",
    val specificIssue: String = "",
    val technician: String = "SDMC Technician",
    val eta: String = "2 Days"
)

@Dao
interface AssetDao {
    @Query("SELECT * FROM assets")
    fun getAllAssets(): Flow<List<Asset>>

    @Query("SELECT * FROM assets LIMIT 1")
    suspend fun getAllAssetsOnce(): List<Asset>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAsset(asset: Asset)

    @Update
    suspend fun updateAsset(asset: Asset)

    @Delete
    suspend fun deleteAsset(asset: Asset)
}

@Database(entities = [Asset::class], version = 1)
abstract class AppDatabase : RoomDatabase() {
    abstract fun assetDao(): AssetDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: android.content.Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "namma_shaale_db"
                ).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}

class AssetViewModel(application: android.app.Application) : androidx.lifecycle.AndroidViewModel(application) {
    private val db = AppDatabase.getDatabase(application)
    private val dao = db.assetDao()
    
    val allAssets = dao.getAllAssets().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    init {
        // Seed data in a background thread once
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val current = dao.getAllAssetsOnce()
            if (current.isEmpty()) {
                listOf(
                    Asset("LAB-MIC-01", "Microscope #1", "LAB", "Working"),
                    Asset("SPRT-FB-01", "Football (Pack of 5)", "SPORTS", "Needs Repair", "Est: 3 days | By: Mr. Ramesh (SDMC)"),
                    Asset("LAB-CHM-05", "Chemistry Set", "LAB", "Working"),
                    Asset("TAB-LEN-12", "Lenovo Tablet", "TABLETS", "Broken", "Est: 7 days | By: Authorized Service Center")
                ).forEach { dao.insertAsset(it) }
            }
        }
    }

    fun addAsset(asset: Asset) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { dao.insertAsset(asset) }
    }

    fun updateAsset(asset: Asset) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { dao.updateAsset(asset) }
    }
}

// Better ViewModel Factory / simple usage in Compose
class AssetViewModelFactory(private val application: android.app.Application) : androidx.lifecycle.ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return AssetViewModel(application) as T
    }
}

fun syncAssetToFirestore(asset: Asset) {
    // Local Demo: Sync to cloud disabled to ensure zero-error runtime
    Log.d("DemoMode", "Asset sync triggered for: ${asset.name}")
}

sealed class Screen {
    object Login : Screen()
    object Register : Screen()
    object Dashboard : Screen()
    object Inventory : Screen()
    object AIAssistant : Screen()
    object Reports : Screen()
    object AddAsset : Screen()
    object Audit : Screen()
}

data class BottomNavItem(
    val screen: Screen,
    val label: String,
    val icon: ImageVector
)

data class ChatMessage(
    val text: String,
    val isUser: Boolean
)

@Composable
fun NammaShaaleApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val viewModel: AssetViewModel = viewModel(
        factory = AssetViewModelFactory(context.applicationContext as android.app.Application)
    )
    val assets by viewModel.allAssets.collectAsState()

    var currentScreen by remember { mutableStateOf<Screen>(Screen.Login) }
    var userRole by remember { mutableStateOf("Teacher") }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    when (val screen = currentScreen) {
        is Screen.Login -> LoginScreen(
            onLogin = { username, password, role ->
                if (username.isBlank() || password.isBlank()) {
                    errorMessage = "Please enter both username and password"
                    return@LoginScreen
                }
                // Simulated Login for demo
                isLoading = true
                userRole = role
                currentScreen = Screen.Dashboard
                isLoading = false
            },
            onRegisterClick = { 
                errorMessage = null
                successMessage = null
                currentScreen = Screen.Register 
            },
            successMessage = successMessage,
            errorMessage = errorMessage,
            isLoading = isLoading,
            onMessageDismiss = { 
                successMessage = null
                errorMessage = null
            }
        )
        is Screen.Register -> RegistrationScreen(
            onCreateAccount = { fullName, username, password, _ ->
                if (fullName.isBlank() || username.isBlank() || password.isBlank()) {
                    errorMessage = "All fields are required"
                    return@RegistrationScreen
                }
                // Simulated Registration for demo
                successMessage = "Registration successful!"
                currentScreen = Screen.Login
            },
            onSignInClick = { 
                errorMessage = null
                successMessage = null
                currentScreen = Screen.Login 
            },
            errorMessage = errorMessage,
            isLoading = isLoading
        )
        else -> MainAppScreen(
            role = userRole,
            currentScreen = screen,
            onNavigate = { currentScreen = it },
            assets = assets,
            onAssetAdded = { newAsset ->
                viewModel.addAsset(newAsset)
                successMessage = "Asset added successfully!"
            },
            onLogout = {
                currentScreen = Screen.Login
            },
            onUpdateAsset = { viewModel.updateAsset(it) }
        )
    }
}

private fun performLogin(
    auth: FirebaseAuth,
    db: FirebaseFirestore,
    email: String,
    password: String,
    onSuccess: (String) -> Unit,
    onFailure: (String) -> Unit
) {
    auth.signInWithEmailAndPassword(email, password)
        .addOnSuccessListener { result ->
            val uid = result.user?.uid ?: ""
            db.collection("users").document(uid).get()
                .addOnSuccessListener { doc ->
                    onSuccess(doc.getString("role") ?: "Teacher")
                }
                .addOnFailureListener {
                    onFailure("Login success, but failed to fetch role.")
                }
        }
        .addOnFailureListener { e ->
            val msg = when ((e as? FirebaseAuthException)?.errorCode) {
                "ERROR_WRONG_PASSWORD" -> "Invalid username or password"
                "ERROR_USER_NOT_FOUND" -> "User does not exist. Please register first"
                else -> "Invalid username or password"
            }
            onFailure(msg)
        }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(
    @Suppress("UNUSED_PARAMETER") role: String,
    currentScreen: Screen,
    onNavigate: (Screen) -> Unit,
    assets: List<Asset>,
    onAssetAdded: (Asset) -> Unit,
    onLogout: () -> Unit,
    onUpdateAsset: (Asset) -> Unit
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val navItems = listOf(
        BottomNavItem(Screen.Dashboard, "Home", Icons.Default.Home),
        BottomNavItem(Screen.Inventory, "Inventory", Icons.Default.Inventory),
        BottomNavItem(Screen.AIAssistant, "AI Assistant", Icons.Default.SmartToy),
        BottomNavItem(Screen.Reports, "Reports", Icons.Default.Assessment)
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Spacer(Modifier.height(24.dp))
                Text("Namma Shaale", modifier = Modifier.padding(16.dp), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Emerald500)
                HorizontalDivider()
                navItems.forEach { item ->
                    NavigationDrawerItem(
                        label = { Text(item.label) },
                        selected = currentScreen::class == item.screen::class,
                        onClick = { 
                            onNavigate(item.screen)
                            scope.launch { drawerState.close() }
                        },
                        icon = { Icon(item.icon, null) },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )
                }
                Spacer(Modifier.weight(1f))
                NavigationDrawerItem(
                    label = { Text("Logout") },
                    selected = false,
                    onClick = { onLogout() },
                    icon = { Icon(Icons.AutoMirrored.Filled.Logout, null) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Namma Shaale") },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, null)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
                )
            }
        ) { paddingValues ->
            when (currentScreen) {
                Screen.Dashboard -> DashboardContent(
                    role = role, 
                    padding = paddingValues, 
                    assets = assets, 
                    onLogout = onLogout, 
                    onAuditNow = { onNavigate(Screen.Audit) }
                )
                Screen.Inventory -> InventoryContent(padding = paddingValues, assets = assets, onAddAssetClick = { onNavigate(Screen.AddAsset) })
                Screen.AIAssistant -> AIAssistantContent(padding = paddingValues, assets = assets)
                Screen.Reports -> ReportsContent(padding = paddingValues, assets = assets) 
                Screen.AddAsset -> AddAssetContent(padding = paddingValues, onRegisterAsset = { asset -> onAssetAdded(asset); onNavigate(Screen.Inventory) }, onClose = { onNavigate(Screen.Inventory) })
                Screen.Audit -> AuditContent(padding = paddingValues, assets = assets, onBack = { onNavigate(Screen.Inventory) }, onUpdateAsset = onUpdateAsset)
                else -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(text = "Screen Not Found", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

// ==================== LOGIN & REGISTRATION ====================
@Composable
fun LoginScreen(
    onLogin: (String, String, String) -> Unit,
    onRegisterClick: () -> Unit,
    successMessage: String?,
    errorMessage: String?,
    isLoading: Boolean = false,
    @Suppress("UNUSED_PARAMETER") onMessageDismiss: () -> Unit
) {
    var selectedRole by remember { mutableStateOf("Teacher") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF064E3B)), contentAlignment = Alignment.Center) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(Color(0xFFF8FAFC))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(28.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(Emerald500)) {
                    Box(modifier = Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                        Icon(imageVector = Icons.Default.Inventory2, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
                    }
                }

                Spacer(Modifier.height(24.dp))
                Text("Namma-Shaale", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                Text("Intelligent Asset Management", fontSize = 16.sp, color = Color(0xFF64748B))

                Spacer(Modifier.height(32.dp))

                if (successMessage != null) {
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFDCFCE7)), shape = RoundedCornerShape(12.dp)) {
                        Text(
                            text = successMessage,
                            color = Color(0xFF166534),
                            modifier = Modifier.padding(14.dp).fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }

                if (errorMessage != null) {
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFEE2E2)), shape = RoundedCornerShape(12.dp)) {
                        Text(
                            text = errorMessage,
                            color = Color(0xFFB91C1C),
                            modifier = Modifier.padding(14.dp).fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }

                Row(modifier = Modifier.fillMaxWidth().background(Color(0xFFE2E8F0), RoundedCornerShape(14.dp)).padding(4.dp)) {
                    LoginRoleSelector("Teacher", selectedRole) { selectedRole = it }
                    LoginRoleSelector("Admin", selectedRole) { selectedRole = it }
                }

                Spacer(Modifier.height(28.dp))
                OutlinedTextFieldWithIcon(username, "Username", Icons.Outlined.Person, enabled = !isLoading) { username = it }
                Spacer(Modifier.height(20.dp))
                OutlinedTextFieldWithIcon(password, "Password", Icons.Outlined.Lock, true, passwordVisible, { passwordVisible = !passwordVisible }, enabled = !isLoading) { password = it }

                Spacer(Modifier.height(32.dp))
                Button(
                    onClick = { onLogin(username, password, selectedRole) },
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth().height(58.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(Emerald500)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Sign In →", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(24.dp))
                Text(
                    "New Teacher? Register here",
                    color = Emerald500,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(enabled = !isLoading) { onRegisterClick() }
                )

                Spacer(Modifier.height(32.dp))
                Text(
                    "ACCESS RESTRICTED TO SCHOOL SDMC MEMBERS.",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun OutlinedTextFieldWithIcon(
    value: String,
    label: String,
    icon: ImageVector,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onVisibilityChange: () -> Unit = {},
    enabled: Boolean = true,
    onValueChange: (String) -> Unit
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = icon, contentDescription = null, tint = Color(0xFF334155), modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, fontWeight = FontWeight.SemiBold, color = Color(0xFF0F172A))
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            singleLine = true,
            enabled = enabled,
            visualTransformation = if (isPassword && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
            trailingIcon = if (isPassword) {
                {
                    IconButton(onClick = onVisibilityChange, enabled = enabled) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = null
                        )
                    }
                }
            } else null
        )
    }
}

@Composable
fun RegistrationScreen(
    onCreateAccount: (String, String, String, String) -> Unit,
    onSignInClick: () -> Unit,
    errorMessage: String? = null,
    isLoading: Boolean = false
) {
    var fullName by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf("Teacher") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF08142E)), contentAlignment = Alignment.Center) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(Color(0xFFF8FAFC))
        ) {
            Column(
                modifier = Modifier.padding(28.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(Color(0xFF2563EB))) {
                    Box(Modifier.size(72.dp), Alignment.Center) {
                        Icon(imageVector = Icons.Default.Shield, contentDescription = null, tint = Color.White, modifier = Modifier.size(40.dp))
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text("Namma-Shaale", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text("Account Registration", color = Color(0xFF64748B))

                Spacer(Modifier.height(28.dp))

                if (errorMessage != null) {
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFEE2E2)), shape = RoundedCornerShape(12.dp)) {
                        Text(
                            text = errorMessage,
                            color = Color(0xFFB91C1C),
                            modifier = Modifier.padding(14.dp).fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name") },
                    placeholder = { Text("E.g. Mr. Satish Kumar") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    enabled = !isLoading
                )

                Spacer(Modifier.height(20.dp))

                Text("Select Role", fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.Start))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    RadioButton(selected = selectedRole == "Teacher", onClick = { selectedRole = "Teacher" }, enabled = !isLoading)
                    Text("Teacher", modifier = Modifier.padding(start = 8.dp))
                    Spacer(Modifier.width(32.dp))
                    RadioButton(selected = selectedRole == "Admin", onClick = { selectedRole = "Admin" }, enabled = !isLoading)
                    Text("Admin", modifier = Modifier.padding(start = 8.dp))
                }

                Spacer(Modifier.height(20.dp))
                OutlinedTextFieldWithIcon(username, "Username", Icons.Outlined.Person, enabled = !isLoading) { username = it }
                Spacer(Modifier.height(20.dp))
                OutlinedTextFieldWithIcon(password, "Password", Icons.Outlined.Lock, true, false, {}, enabled = !isLoading) { password = it }

                Spacer(Modifier.height(32.dp))

                Button(
                    onClick = { onCreateAccount(fullName, username, password, selectedRole) },
                    modifier = Modifier.fillMaxWidth().height(58.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(Color(0xFF2563EB)),
                    enabled = !isLoading
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Create Account →", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(20.dp))
                Text(
                    "Already have an account? Sign In",
                    color = Color(0xFF2563EB),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(enabled = !isLoading) { onSignInClick() }
                )
            }
        }
    }
}

// ==================== DASHBOARD ====================
@Composable
fun DashboardContent(
    @Suppress("UNUSED_PARAMETER") role: String,
    padding: PaddingValues,
    assets: List<Asset>,
    onLogout: () -> Unit,
    onAuditNow: () -> Unit
) {
    // Calculate Dynamic Stats as per PDF requirements
    val totalAssets = assets.size
    val workingCount = assets.count { it.status == "Working" }
    val repairCount = assets.count { it.status == "Needs Repair" }
    val brokenCount = assets.count { it.status == "Broken" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .padding(padding)
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column {
                Text(
                    "Dashboard",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A)
                )
                Text(
                    "School Asset Health Summary",
                    fontSize = 14.sp,
                    color = Color.Gray
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { onLogout() },
                        shape = RoundedCornerShape(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Black),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Logout", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { onAuditNow() },
                        shape = RoundedCornerShape(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Black),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("Audit Now", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        val calendar = Calendar.getInstance()
        val currentDay = calendar.get(Calendar.DAY_OF_MONTH)

        if (currentDay in 1..7) {
            Spacer(modifier = Modifier.height(10.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "Reminder: Monthly Asset Audit Check is due this week",
                    modifier = Modifier.padding(12.dp),
                    color = Color(0xFF92400E),
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            StatCard(Modifier.weight(1f), "Total", totalAssets.toString(), Icons.Default.Inventory, Emerald500)
            StatCard(Modifier.weight(1f), "Working", workingCount.toString(), Icons.Default.CheckCircle, Color(0xFF22C55E))
            StatCard(Modifier.weight(1f), "Repair", repairCount.toString(), Icons.Default.Build, Amber500)
            StatCard(Modifier.weight(1f), "Broken", brokenCount.toString(), Icons.Default.Error, Rose500)
        }

        Spacer(Modifier.height(24.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
            ConditionDistributionCard(Modifier.weight(1f))
            AssetHealthByCategoryCard(Modifier.weight(1f))
        }

        Spacer(Modifier.height(24.dp))

        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(Color.White)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Items Needing Attention", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("Launch Audit", color = Color(0xFF2563EB), fontWeight = FontWeight.Medium, modifier = Modifier.clickable { onAuditNow() })
                }
                Spacer(Modifier.height(12.dp))
                AttentionItem("Football (Pack of 5)", "Est: 3 days | By: Mr. Ramesh (SDMC)", "NEEDS REPAIR")
                AttentionItem("Lenovo Tablet", "Est: 7 days | By: Authorized Service Center", "BROKEN")
                AttentionItem("Math Geometry Set", "Est: 2 days | By: Local Carpenter", "NEEDS REPAIR")
            }
        }
    }
}

@Composable
fun StatCard(modifier: Modifier = Modifier, title: String, value: String, icon: ImageVector, color: Color) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp), 
        colors = CardDefaults.cardColors(Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(value, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text(title, fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun ConditionDistributionCard(modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(Color.White)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Condition Distribution", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            Box(modifier = Modifier.size(160.dp).align(Alignment.CenterHorizontally), contentAlignment = Alignment.Center) {
                Box(modifier = Modifier.size(140.dp).clip(RoundedCornerShape(999.dp)).background(Color(0xFF22C55E)))
                Box(modifier = Modifier.size(100.dp).clip(RoundedCornerShape(999.dp)).background(Color.White))
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.Center) {
                LegendDot(Color(0xFF22C55E), "Working: 7")
                LegendDot(Color(0xFFFB923C), "Needs Repair: 2")
                LegendDot(Color(0xFFEF4444), "Broken: 1")
            }
        }
    }
}

@Composable
fun AssetHealthByCategoryCard(modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(Color.White)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Asset Health by Category", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BarRow("Sports", 0.7f, Color(0xFF22C55E))
                BarRow("Lab", 0.85f, Color(0xFF22C55E))
                BarRow("Tablets", 0.4f, Color(0xFFEF4444))
                BarRow("Other", 0.6f, Color(0xFFFB923C))
            }
        }
    }
}

@Composable
fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 6.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(999.dp)).background(color))
        Spacer(Modifier.width(4.dp))
        Text(text, fontSize = 12.sp)
    }
}

@Composable
fun BarRow(label: String, progress: Float, color: Color) {
    Column {
        Text(label, fontSize = 14.sp)
        Box(modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(Color.LightGray)) {
            Box(modifier = Modifier.fillMaxWidth(progress).height(12.dp).clip(RoundedCornerShape(6.dp)).background(color))
        }
    }
}

@Composable
fun AttentionItem(title: String, subtitle: String, status: String) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), colors = CardDefaults.cardColors(Color.White)) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Medium)
                Text(subtitle, fontSize = 13.sp, color = Color.Gray)
            }
            Text(status, color = if (status == "BROKEN") Color(0xFFEF4444) else Color(0xFFFB923C), fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }
}

@Composable
fun AuditContent(
    padding: PaddingValues,
    assets: List<Asset>,
    onBack: () -> Unit,
    onUpdateAsset: (Asset) -> Unit
) {
    var currentIndex by remember { mutableStateOf(0) }
    var selectedCondition by remember { mutableStateOf("") }
    var malfunctionPart by remember { mutableStateOf("") }

    if (assets.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            Text("No assets available for audit")
        }
        return
    }

    val asset = assets[currentIndex]

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFFF8FAFC)).padding(padding).verticalScroll(rememberScrollState())
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(250.dp).background(Color(0xFF94A3B8))) {
            Column(modifier = Modifier.align(Alignment.BottomStart).padding(20.dp)) {
                Text(text = asset.category, color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = asset.name, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text(text = asset.serial, color = Color.White)
            }
        }

        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "\"Current condition of this resource?\"", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = Color(0xFF64748B), fontStyle = FontStyle.Italic)
                Spacer(modifier = Modifier.height(20.dp))

                AuditOptionCard("WORKING", "Resource is in good state", Color(0xFF22C55E), selectedCondition == "Working") { selectedCondition = "Working" }
                Spacer(modifier = Modifier.height(12.dp))
                AuditOptionCard("NEEDS REPAIR", "Functional but requires attention", Color(0xFFFB923C), selectedCondition == "Needs Repair") { selectedCondition = "Needs Repair" }
                Spacer(modifier = Modifier.height(12.dp))
                AuditOptionCard("BROKEN / LOST", "Not usable or missing", Color(0xFFEF4444), selectedCondition == "Broken") { selectedCondition = "Broken" }

                if (selectedCondition == "Needs Repair" || selectedCondition == "Broken") {
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(text = "Which part is malfunctioning?", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = malfunctionPart,
                        onValueChange = { malfunctionPart = it },
                        placeholder = { Text("e.g. Display screen, Leg joint, Battery") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                Button(
                    onClick = {
                        val updatedAsset = asset.copy(
                            status = selectedCondition,
                            specificIssue = if (selectedCondition == "Needs Repair" || selectedCondition == "Broken") malfunctionPart else ""
                        )
                        onUpdateAsset(updatedAsset)
                        
                        if (currentIndex < assets.lastIndex) {
                            currentIndex++
                            selectedCondition = ""
                            malfunctionPart = ""
                        } else {
                            onBack()
                        }
                    },
                    enabled = selectedCondition.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Black)
                ) {
                    Text(text = if (currentIndex < assets.lastIndex) "Next Asset" else "Finish Audit", color = Color.White, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
fun AuditOptionCard(title: String, subtitle: String, color: Color, selected: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.12f)),
        border = BorderStroke(width = if (selected) 2.dp else 1.dp, color = color)
    ) {
        Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            val icon = when (title) { "WORKING" -> Icons.Default.CheckCircle; "NEEDS REPAIR" -> Icons.Default.Warning; else -> Icons.Default.Cancel }
            Icon(imageVector = icon, contentDescription = null, tint = color)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, color = color, fontWeight = FontWeight.Bold)
                Text(text = subtitle, color = color.copy(alpha = 0.8f), fontSize = 13.sp)
            }
            Icon(imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = color)
        }
    }
}

// ==================== INVENTORY ====================
@Composable
fun InventoryContent(padding: PaddingValues, assets: List<Asset>, onAddAssetClick: () -> Unit) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredAssets = assets.filter { it.name.contains(searchQuery, true) || it.serial.contains(searchQuery, true) }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF8FAFC)).padding(padding).padding(16.dp)) {
        Text("Asset Registry", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
        Text("Track and manage school property", fontSize = 16.sp, color = Color(0xFF64748B))

        Spacer(Modifier.height(20.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search by name or serial...") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = onAddAssetClick,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(Color(0xFF2563EB))
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Add Asset")
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)).padding(vertical = 12.dp, horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("ASSET INFO", fontWeight = FontWeight.Bold, modifier = Modifier.weight(2.5f))
            Text("CATEGORY", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("CONDITION", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        }

        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            filteredAssets.forEach { asset -> AssetTableRow(asset) }
        }
    }
}

@Composable
fun AssetTableRow(asset: Asset) {
    Row(
        modifier = Modifier.fillMaxWidth().background(Color.White).border(1.dp, Color(0xFFE2E8F0)).padding(vertical = 14.dp, horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(2.5f)) {
            Text(asset.name, fontWeight = FontWeight.Medium, fontSize = 15.sp)
            Text(asset.serial, fontSize = 13.sp, color = Color.Gray)
            if (asset.specificIssue.isNotEmpty()) {
                Text(asset.specificIssue, fontSize = 12.sp, color = Color(0xFF64748B))
            }
        }
        Text(asset.category, modifier = Modifier.weight(1f), fontSize = 14.sp, color = Color.Gray)
        Text(
            asset.status.uppercase(),
            modifier = Modifier.weight(1f),
            color = when (asset.status) { "Working" -> Color(0xFF22C55E); "Needs Repair" -> Color(0xFFFB923C); else -> Color(0xFFEF4444) },
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
    }
}

// ==================== ADD NEW ASSET ====================
@Composable
fun AddAssetContent(padding: PaddingValues, onRegisterAsset: (Asset) -> Unit, onClose: () -> Unit) {
    var assetName by remember { mutableStateOf("") }
    var serial by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Other") }
    var condition by remember { mutableStateOf("Working") }
    var repairEst by remember { mutableStateOf("") }
    var technician by remember { mutableStateOf("") }

    val categories = listOf("LAB", "SPORTS", "TABLETS", "OTHER")
    val conditions = listOf("Working", "Needs Repair", "Broken")
    val isIssueCondition = condition == "Needs Repair" || condition == "Broken"

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF8FAFC)).padding(padding).padding(16.dp).verticalScroll(rememberScrollState())) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Add New School Asset", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Close") }
        }

        Spacer(Modifier.height(24.dp))
        OutlinedTextField(value = assetName, onValueChange = { assetName = it }, label = { Text("Asset Name") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(value = serial, onValueChange = { serial = it }, label = { Text("Serial Number") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
        Spacer(Modifier.height(16.dp))
        
        Text("Category", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        ExposedDropdownMenuBox(selectedValue = category, options = categories, onValueChange = { category = it })

        Spacer(Modifier.height(16.dp))
        Text("Condition", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        ExposedDropdownMenuBox(selectedValue = condition, options = conditions, onValueChange = { condition = it })

        if (isIssueCondition) {
            Spacer(Modifier.height(16.dp))
            Text("Repair Est (Days)", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = repairEst, onValueChange = { repairEst = it }, placeholder = { Text("e.g., 3 days") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
            
            Spacer(Modifier.height(16.dp))
            Text("Technician", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = technician, onValueChange = { technician = it }, placeholder = { Text("e.g., Mr. Satish") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
        }

        Spacer(Modifier.height(32.dp))
        Button(
            onClick = {
                if (assetName.isNotBlank() && serial.isNotBlank()) {
                    onRegisterAsset(Asset(assetName, serial, category, condition, if (isIssueCondition) "Est: $repairEst | By: $technician" else "", if (isIssueCondition) technician else "SDMC Technician", if (isIssueCondition) repairEst else "2 Days"))
                }
            },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(Color(0xFF2563EB))
        ) {
            Text("Register Asset", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExposedDropdownMenuBox(selectedValue: String, options: List<String>, onValueChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(value = selectedValue, onValueChange = {}, readOnly = true, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) }, modifier = Modifier.menuAnchor().fillMaxWidth(), shape = RoundedCornerShape(12.dp))
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { onValueChange(option); expanded = false }) }
        }
    }
}

// ==================== AI ASSISTANT ====================
@Composable
fun AIAssistantContent(padding: PaddingValues, assets: List<Asset>) {
    var userInput by remember { mutableStateOf("") }
    val chatMessages = remember { mutableStateListOf<ChatMessage>() }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF8FAFC)).padding(padding)) {
        Box(modifier = Modifier.fillMaxWidth().background(Color(0xFF0F172A)).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.SmartToy, null, tint = Color.White, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Inventory AI Expert", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("POWERED BY GEMINI AI", color = Color(0xFF94A3B8), fontSize = 12.sp)
                }
            }
        }

        Column(modifier = Modifier.weight(1f).padding(16.dp).verticalScroll(rememberScrollState())) {
            if (chatMessages.isEmpty()) {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
                    Text("Hello! I am your Namma-Shaale AI Assistant.\n\nI can help you analyze your school's inventory, suggest repair strategies, or answer questions about your assets.\n\nHow can I help you today?", modifier = Modifier.padding(16.dp), color = Color(0xFF0F172A))
                }
            }

            chatMessages.forEach { message ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start) {
                    Card(colors = CardDefaults.cardColors(containerColor = if (message.isUser) Color(0xFF2563EB) else Color.White), shape = RoundedCornerShape(16.dp)) {
                        Text(message.text, modifier = Modifier.padding(12.dp), color = if (message.isUser) Color.White else Color(0xFF0F172A))
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth().background(Color.White).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = userInput, onValueChange = { userInput = it }, placeholder = { Text("Ask anything about the inventory...") }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(30.dp), singleLine = true)
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    if (userInput.isNotBlank()) {
                        val query = userInput.trim()
                        chatMessages.add(ChatMessage(query, true))
                        val response = "Thank you for your query. The current inventory has ${assets.size} assets. Out of these, ${assets.count { it.status == "Working" }} are working. Feel free to explore specific items."
                        chatMessages.add(ChatMessage(response, false))
                        userInput = ""
                    }
                },
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(999.dp)).background(Color(0xFF2563EB))
            ) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = Color.White) }
        }
    }
}

// ==================== REPORTS ====================
@Composable
fun ReportsContent(padding: PaddingValues, assets: List<Asset>) {
    var reportGenerated by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF1F5F9)).padding(padding).padding(16.dp).verticalScroll(rememberScrollState())) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("SDMC Audit Summary", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                Text("Generated for your school", fontSize = 14.sp, color = Color.Gray)
            }
            Button(onClick = { reportGenerated = true }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))) {
                Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Generate Report")
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (!reportGenerated) {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(modifier = Modifier.fillMaxWidth().padding(36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(imageVector = Icons.Default.Description, contentDescription = null, modifier = Modifier.size(64.dp), tint = Color(0xFF94A3B8))
                    Spacer(modifier = Modifier.height(20.dp))
                    Text("No Audit Report Generated", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Click on 'Generate Report'\nto view school health status.", textAlign = TextAlign.Center, color = Color.Gray)
                }
            }
        } else {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, Color(0xFFE2E8F0))) {
                Column(modifier = Modifier.fillMaxWidth().padding(24.dp)) {
                    Text("Inventory Status Report", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2563EB))
                    Spacer(modifier = Modifier.height(18.dp))
                    Text("Total Managed Assets: ${assets.size}", fontWeight = FontWeight.Bold)
                    Text("Assets needing SDMC attention: ${assets.count { it.status != "Working" }}", color = Color.Red)
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(20.dp))
                    
                    Text("1. Detailed Condition Summary", color = Color(0xFF2563EB), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Spacer(modifier = Modifier.height(14.dp))
                    
                    assets.filter { it.status != "Working" }.forEach { asset ->
                        Text("• ${asset.name} (${asset.serial}): ${asset.status.uppercase()}", color = Color.DarkGray)
                        if (asset.specificIssue.isNotEmpty()) {
                            Text("  Issue: ${asset.specificIssue}", fontSize = 12.sp, color = Color.Gray)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                    Button(
                        onClick = { /* In a real app, use Intent.ACTION_SEND */ },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Black)
                    ) {
                        Icon(Icons.Default.Share, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Share Summary PDF")
                    }
                }
            }
        }
    }
}

// ==================== HELPER ====================
@Composable
fun RowScope.LoginRoleSelector(role: String, selectedRole: String, onSelect: (String) -> Unit) {
    val isSelected = role == selectedRole
    Box(
        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (isSelected) Color.White else Color.Transparent).clickable { onSelect(role) }.padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(role, color = if (isSelected) Emerald500 else Color(0xFF64748B), fontWeight = FontWeight.Bold)
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun PreviewApp() {
    NammaShaaleTheme { 
        LoginScreen(
            onLogin = { _, _, _ -> },
            onRegisterClick = {},
            successMessage = null,
            errorMessage = null,
            onMessageDismiss = {}
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun PreviewDashboard() {
    NammaShaaleTheme {
        DashboardContent(
            role = "Teacher",
            padding = PaddingValues(0.dp),
            assets = listOf(
                Asset("Microscope", "SN1", "LAB", "Working"),
                Asset("Football", "SN2", "SPORTS", "Needs Repair")
            ),
            onLogout = {},
            onAuditNow = {}
        )
    }
}
