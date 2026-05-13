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
import com.nammashaale.ui.theme.NammaShaaleTheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.text.font.FontStyle
import java.util.Calendar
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
import com.google.firebase.analytics.analytics
import com.google.firebase.Firebase

class MainActivity : ComponentActivity() {
    private val cameraPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted ->
            if (isGranted) {
                // Permission granted
            }
        }

    private lateinit var analytics: FirebaseAnalytics

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Initialize Firebase directly here
        try {
            FirebaseApp.initializeApp(this)
            analytics = Firebase.analytics
            Log.d("FirebaseSetup", "Firebase initialized successfully")
        } catch (e: Exception) {
            Log.e("FirebaseSetup", "Failed to initialize Firebase: ${e.message}")
        }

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
                NammaShaaleApp(
                    onEvent = { eventName ->
                        try {
                            analytics.logEvent(eventName, null)
                        } catch (e: Exception) {
                            Log.e("FirebaseEvent", "Failed to log event")
                        }
                    }
                )
            }
        }
    }
}

data class Asset(
    val name: String = "",
    val serial: String = "",
    val category: String = "",
    val status: String = "",
    val specificIssue: String = "",
    val technician: String = "SDMC Technician",
    val eta: String = "2 Days"
)

fun syncAssetToFirestore(asset: Asset) {
    try {
        val db = FirebaseFirestore.getInstance()
        db.collection("assets").document(asset.serial).set(asset)
            .addOnSuccessListener { Log.d("Firestore", "Asset successfully written to console!") }
            .addOnFailureListener { e -> Log.w("Firestore", "Error writing document", e) }
    } catch (e: Exception) {
        Log.e("Firestore", "Firestore error: ${e.message}")
    }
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
fun NammaShaaleApp(onEvent: (String) -> Unit = {}) {
    var currentScreen by remember { mutableStateOf<Screen>(Screen.Login) }
    var userRole by remember { mutableStateOf("Teacher") }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }

    val assets = remember {
        mutableStateListOf(
            Asset("Microscope #1", "LAB-MIC-01", "LAB", "Working"),
            Asset("Football (Pack of 5)", "SPRT-FB-01", "SPORTS", "Needs Repair", "Est: 3 days | By: Mr. Ramesh (SDMC)"),
            Asset("Chemistry Set", "LAB-CHM-05", "LAB", "Working"),
            Asset("Lenovo Tablet", "TAB-LEN-12", "TABLETS", "Broken", "Est: 7 days | By: Authorized Service Center"),
            Asset("Cricket Kit", "SPRT-CK-02", "SPORTS", "Working"),
            Asset("Projector", "OTH-PRO-01", "OTHER", "Working"),
            Asset("Beaker Set", "LAB-BKR-03", "LAB", "Working"),
            Asset("Samsung Tab S5", "TAB-SAM-08", "TABLETS", "Working"),
            Asset("Math Geometry Set", "OTH-GEO-02", "OTHER", "Needs Repair", "Est: 2 days | By: Local Carpenter"),
            Asset("Badminton Racket", "SPRT-BR-05", "SPORTS", "Working")
        )
    }

    // Dynamic connection to Firebase Console
    LaunchedEffect(Unit) {
        try {
            db.collection("assets").addSnapshotListener { snapshot, e ->
                if (e != null || snapshot == null) return@addSnapshotListener
                
                val firestoreAssets = snapshot.toObjects(Asset::class.java)
                for (fa in firestoreAssets) {
                    val index = assets.indexOfFirst { it.serial == fa.serial }
                    if (index != -1) {
                        assets[index] = fa
                    } else {
                        assets.add(0, fa)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("FirestoreListen", "Could not listen to Firestore: ${e.message}")
        }
    }

    when (val screen = currentScreen) {
        is Screen.Login -> LoginScreen(
            onLogin = { username, password, role ->
                if (username.isBlank() || password.isBlank()) {
                    errorMessage = "Please enter both username and password"
                    return@LoginScreen
                }
                isLoading = true
                errorMessage = null
                val email = if (username.contains("@")) username else "$username@nammashaale.com"
                
                // Existence check: Search by username or email in Firestore
                db.collection("users").whereEqualTo("username", username).get()
                    .addOnSuccessListener { docsByUsername ->
                        if (docsByUsername.isEmpty) {
                            db.collection("users").whereEqualTo("email", email).get()
                                .addOnSuccessListener { docsByEmail ->
                                    if (docsByEmail.isEmpty) {
                                        errorMessage = "User does not exist. Please register first"
                                        isLoading = false
                                    } else {
                                        val userData = docsByEmail.documents[0]
                                        performLogin(auth, db, userData.getString("email") ?: email, password, { newRole ->
                                            userRole = newRole
                                            currentScreen = Screen.Dashboard
                                            onEvent("user_login")
                                            isLoading = false
                                        }, { err ->
                                            errorMessage = err
                                            isLoading = false
                                        })
                                    }
                                }
                                .addOnFailureListener {
                                    errorMessage = "Network error. Please try again."
                                    isLoading = false
                                }
                        } else {
                            val userData = docsByUsername.documents[0]
                            performLogin(auth, db, userData.getString("email") ?: email, password, { newRole ->
                                userRole = newRole
                                currentScreen = Screen.Dashboard
                                onEvent("user_login")
                                isLoading = false
                            }, { err ->
                                errorMessage = err
                                isLoading = false
                            })
                        }
                    }
                    .addOnFailureListener {
                        errorMessage = "Connection failed. Please check internet."
                        isLoading = false
                    }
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
            onCreateAccount = { fullName, username, password, role ->
                if (fullName.isBlank() || username.isBlank() || password.isBlank()) {
                    errorMessage = "All fields are required"
                    return@RegistrationScreen
                }
                isLoading = true
                errorMessage = null
                val email = if (username.contains("@")) username else "$username@nammashaale.com"
                
                auth.createUserWithEmailAndPassword(email, password)
                    .addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            val userId = auth.currentUser?.uid ?: ""
                            val userMap = hashMapOf(
                                "fullName" to fullName,
                                "username" to username,
                                "email" to email,
                                "role" to role,
                                "uid" to userId,
                                "createdAt" to Timestamp.now()
                            )
                            db.collection("users").document(userId).set(userMap)
                                .addOnSuccessListener {
                                    successMessage = "Registration as ${role.lowercase()} successful!"
                                    currentScreen = Screen.Login
                                    onEvent("user_register")
                                    isLoading = false
                                }
                                .addOnFailureListener {
                                    errorMessage = "Account created, but database sync failed."
                                    isLoading = false
                                }
                        } else {
                            val e = task.exception
                            errorMessage = when {
                                e is FirebaseAuthUserCollisionException -> "The email address is already in use by another account. Please login."
                                e?.message?.contains("API key not valid", ignoreCase = true) == true -> "Internal error: Invalid configuration."
                                else -> e?.localizedMessage ?: "Registration failed."
                            }
                            isLoading = false
                        }
                    }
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
                assets.add(0, newAsset)
                syncAssetToFirestore(newAsset) // Update console dynamically
                successMessage = "Asset added successfully!"
                onEvent("asset_added")
            },
            onLogout = {
                auth.signOut()
                currentScreen = Screen.Login
                onEvent("user_logout")
            }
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

@Composable
fun MainAppScreen(
    role: String,
    currentScreen: Screen,
    onNavigate: (Screen) -> Unit,
    assets: MutableList<Asset>,
    onAssetAdded: (Asset) -> Unit,
    onLogout: () -> Unit
) {

    val navItems = listOf(
        BottomNavItem(Screen.Dashboard, "Home", Icons.Default.Home),
        BottomNavItem(Screen.Inventory, "Inventory", Icons.Default.Inventory),
        BottomNavItem(Screen.AIAssistant, "AI Assistant", Icons.Default.SmartToy),
        BottomNavItem(Screen.Reports, "Reports", Icons.Default.Assessment)
    )

    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                navItems.forEach { item ->
                    val selected = currentScreen::class == item.screen::class
                    NavigationBarItem(
                        selected = selected,
                        onClick = { onNavigate(item.screen) },
                        icon = { Icon(imageVector = item.icon, contentDescription = item.label) },
                        label = { Text(item.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF2563EB),
                            selectedTextColor = Color(0xFF2563EB)
                        )
                    )
                }
            }
        }
    ) { paddingValues ->
        when (currentScreen) {
            Screen.Dashboard -> DashboardContent(role = role, padding = paddingValues, onLogout = onLogout, onAuditNow = { onNavigate(Screen.Audit) })
            Screen.Inventory -> InventoryContent(padding = paddingValues, assets = assets, onAddAssetClick = { onNavigate(Screen.AddAsset) })
            Screen.AIAssistant -> AIAssistantContent(padding = paddingValues, assets = assets)
            Screen.Reports -> ReportsContent(padding = paddingValues)
            Screen.AddAsset -> AddAssetContent(padding = paddingValues, onRegisterAsset = { asset -> onAssetAdded(asset); onNavigate(Screen.Inventory) }, onClose = { onNavigate(Screen.Inventory) })
            Screen.Audit -> AuditContent(padding = paddingValues, assets = assets, onBack = { onNavigate(Screen.Inventory) })
            else -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(text = "Screen Not Found", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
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
    onMessageDismiss: () -> Unit
) {
    var selectedRole by remember { mutableStateOf("Teacher") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF08142E)), contentAlignment = Alignment.Center) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(Color(0xFFF8FAFC))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(28.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(Color(0xFF2563EB))) {
                    Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                        Icon(imageVector = Icons.Default.Shield, contentDescription = null, tint = Color.White, modifier = Modifier.size(40.dp))
                    }
                }

                Spacer(Modifier.height(24.dp))
                Text("Namma-Shaale", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                Text("School Inventory Access", fontSize = 15.sp, color = Color(0xFF64748B))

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
                    colors = ButtonDefaults.buttonColors(Color(0xFF2563EB))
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
                    color = Color(0xFF2563EB),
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
    role: String,
    padding: PaddingValues,
    onLogout: () -> Unit,
    onAuditNow: () -> Unit
) {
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
                        Icon(imageVector = Icons.Default.Logout, contentDescription = null, tint = Color.White)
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

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Total Assets", "10", Icons.Default.Inventory, Color(0xFF3B82F6))
            StatCard("Working", "7", Icons.Default.CheckCircle, Color(0xFF22C55E))
            StatCard("Needs Repair", "2", Icons.Default.Warning, Color(0xFFFB923C))
            StatCard("Broken / Lost", "1", Icons.Default.Error, Color(0xFFEF4444))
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
fun StatCard(title: String, value: String, icon: ImageVector, color: Color) {
    Card(modifier = Modifier.width(85.dp), shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(Color.White)) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = color, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(8.dp))
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(title, fontSize = 12.sp, color = Color.Gray, textAlign = TextAlign.Center)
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
    assets: MutableList<Asset>,
    onBack: () -> Unit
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
                        assets[currentIndex] = updatedAsset
                        syncAssetToFirestore(updatedAsset) // Dynamically sync audit updates
                        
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
            Icon(imageVector = Icons.Default.KeyboardArrowRight, contentDescription = null, tint = color)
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
            ) { Icon(Icons.Default.Send, contentDescription = null, tint = Color.White) }
        }
    }
}

// ==================== REPORTS ====================
@Composable
fun ReportsContent(padding: PaddingValues) {
    var reportGenerated by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF1F5F9)).padding(padding).padding(16.dp).verticalScroll(rememberScrollState())) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("SDMC Audit Summary", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                Text("AI generated school inventory analysis", fontSize = 14.sp, color = Color.Gray)
            }
            Button(onClick = { reportGenerated = true }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))) {
                Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Generate AI Report")
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (!reportGenerated) {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(modifier = Modifier.fillMaxWidth().padding(36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(imageVector = Icons.Default.Description, contentDescription = null, modifier = Modifier.size(64.dp), tint = Color(0xFF94A3B8))
                    Spacer(modifier = Modifier.height(20.dp))
                    Text("No Audit Report Generated", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Click on 'Generate AI Audit Report'\nto view details.", textAlign = TextAlign.Center, color = Color.Gray)
                }
            }
        } else {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, Color(0xFFE2E8F0))) {
                Column(modifier = Modifier.fillMaxWidth().padding(24.dp)) {
                    Text("Audit Report: Namma-Shaale Inventory", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2563EB))
                    Spacer(modifier = Modifier.height(18.dp))
                    Divider(color = Color(0xFFE2E8F0))
                    Spacer(modifier = Modifier.height(18.dp))
                    Text("Date of Audit: Today", color = Color(0xFF334155), fontSize = 14.sp)
                    Text("Auditor: Expert Education Asset Auditor", color = Color(0xFF334155), fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(24.dp))
                    Divider()
                    Spacer(modifier = Modifier.height(20.dp))
                    Text("1. Executive Summary", color = Color(0xFF2563EB), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("This report provides a comprehensive analysis of the educational assets currently managed under the Namma-Shaale Inventory.", lineHeight = 22.sp, color = Color(0xFF334155))
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Overall Resource Health is Good.", color = Color(0xFF2563EB), fontWeight = FontWeight.Bold)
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
        Text(role, color = if (isSelected) Color(0xFF2563EB) else Color(0xFF64748B), fontWeight = FontWeight.Bold)
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun PreviewApp() {
    NammaShaaleTheme { NammaShaaleApp() }
}
