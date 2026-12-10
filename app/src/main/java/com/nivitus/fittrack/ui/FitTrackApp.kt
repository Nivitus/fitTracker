package com.nivitus.fittrack.ui

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nivitus.fittrack.data.model.MealType
import com.nivitus.fittrack.ui.food.AddFoodScreen
import com.nivitus.fittrack.ui.food.FoodDetailScreen
import com.nivitus.fittrack.ui.food.MyFoodsScreen
import com.nivitus.fittrack.ui.food.RecipeEditorScreen
import com.nivitus.fittrack.ui.home.HomeScreen
import com.nivitus.fittrack.ui.onboarding.OnboardingScreen
import com.nivitus.fittrack.ui.profile.EditProfileScreen
import com.nivitus.fittrack.ui.profile.ManageProfilesScreen
import com.nivitus.fittrack.ui.profile.ProfileScreen
import com.nivitus.fittrack.ui.progress.ProgressScreen

/** All routes in one place. */
object Routes {
    const val ONBOARDING = "onboarding"
    const val ADD_USER = "onboarding/add"
    const val HOME = "home"
    const val PROGRESS = "progress"
    const val PROFILE = "profile"
    const val EDIT_PROFILE = "profile/edit"
    const val MANAGE_PROFILES = "profile/manage"
    const val MY_FOODS = "myfoods"
    const val RECIPE = "recipe/{id}"
    const val ADD = "add?meal={meal}"
    const val FOOD = "food/{foodId}?meal={meal}"

    fun add(meal: MealType) = "add?meal=${meal.name}"
    fun food(id: String, meal: MealType) = "food/${Uri.encode(id)}?meal=${meal.name}"
    fun recipe(id: Long) = "recipe/$id"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "Today", Icons.Filled.Home),
    Tab(Routes.PROGRESS, "Progress", Icons.Filled.DateRange),
    Tab(Routes.PROFILE, "Profile", Icons.Filled.Person),
)

@Composable
fun FitTrackApp(vm: AppViewModel) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = tabs.any { it.route == route }
    val snackbar = remember { SnackbarHostState() }
    val needsOnboarding by vm.needsOnboarding.collectAsState()
    // Decide the start screen once; changing it later would reset the navigation graph.
    val start = remember { if (vm.startWithOnboarding) Routes.ONBOARDING else Routes.HOME }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    // Every profile was deleted: back to onboarding.
    LaunchedEffect(needsOnboarding) {
        if (needsOnboarding && route != Routes.ONBOARDING) {
            nav.navigate(Routes.ONBOARDING) { popUpTo(nav.graph.id) { inclusive = true } }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { if (showBar) BottomBar(nav, route) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            NavHost(navController = nav, startDestination = start) {
                composable(Routes.ONBOARDING) {
                    OnboardingScreen(onFinish = { profile, kcal, waist ->
                        vm.completeOnboarding(profile, kcal, waist)
                        nav.navigate(Routes.HOME) { popUpTo(nav.graph.id) { inclusive = true } }
                    })
                }
                composable(Routes.ADD_USER) {
                    OnboardingScreen(
                        addingUser = true,
                        onCancel = { nav.popBackStack() },
                        onFinish = { profile, kcal, waist ->
                            vm.completeOnboarding(profile, kcal, waist)
                            nav.navigate(Routes.HOME) { popUpTo(nav.graph.id) { inclusive = true } }
                        },
                    )
                }
                composable(Routes.HOME) {
                    HomeScreen(
                        vm,
                        onAddFood = { meal -> nav.navigate(Routes.add(meal)) },
                        onAddProfile = { nav.navigate(Routes.ADD_USER) },
                    )
                }
                composable(Routes.PROGRESS) { ProgressScreen(vm) }
                composable(Routes.PROFILE) {
                    ProfileScreen(
                        vm,
                        onEditDetails = { nav.navigate(Routes.EDIT_PROFILE) },
                        onManageProfiles = { nav.navigate(Routes.MANAGE_PROFILES) },
                        onAddProfile = { nav.navigate(Routes.ADD_USER) },
                        onMyFoods = { nav.navigate(Routes.MY_FOODS) },
                    )
                }
                composable(Routes.EDIT_PROFILE) { EditProfileScreen(vm, onBack = { nav.popBackStack() }) }
                composable(Routes.MANAGE_PROFILES) {
                    ManageProfilesScreen(
                        vm,
                        onBack = { nav.popBackStack() },
                        onAdd = { nav.navigate(Routes.ADD_USER) },
                        onEdit = { nav.navigate(Routes.EDIT_PROFILE) },
                    )
                }
                composable(Routes.MY_FOODS) {
                    MyFoodsScreen(
                        vm,
                        onBack = { nav.popBackStack() },
                        onOpenFood = { id -> nav.navigate(Routes.food(id, MealType.forHour(java.time.LocalTime.now().hour))) },
                        onEditRecipe = { id -> nav.navigate(Routes.recipe(id)) },
                    )
                }
                composable(Routes.RECIPE, arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                    RecipeEditorScreen(vm, entry.arguments?.getLong("id") ?: 0L, onBack = { nav.popBackStack() })
                }
                composable(
                    Routes.ADD,
                    arguments = listOf(navArgument("meal") { type = NavType.StringType; defaultValue = MealType.SNACKS.name }),
                ) { entry ->
                    AddFoodScreen(
                        vm = vm,
                        initialMeal = MealType.parse(entry.arguments?.getString("meal")),
                        onBack = { nav.popBackStack() },
                        onOpenFood = { id, meal -> nav.navigate(Routes.food(id, meal)) },
                        onMyFoods = { nav.navigate(Routes.MY_FOODS) },
                        onCustomAdded = { nav.popBackStack(Routes.HOME, inclusive = false) },
                    )
                }
                composable(
                    Routes.FOOD,
                    arguments = listOf(
                        navArgument("foodId") { type = NavType.StringType },
                        navArgument("meal") { type = NavType.StringType; defaultValue = MealType.SNACKS.name },
                    ),
                ) { entry ->
                    FoodDetailScreen(
                        vm = vm,
                        foodId = entry.arguments?.getString("foodId").orEmpty(),
                        initialMeal = MealType.parse(entry.arguments?.getString("meal")),
                        onBack = { nav.popBackStack() },
                        onAdded = { if (!nav.popBackStack(Routes.HOME, inclusive = false)) nav.navigate(Routes.HOME) },
                        onEditRecipe = { id -> nav.navigate(Routes.recipe(id)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomBar(nav: NavHostController, current: String?) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
        tabs.forEach { tab ->
            NavigationBarItem(
                selected = current == tab.route,
                onClick = {
                    if (current != tab.route) {
                        nav.navigate(tab.route) {
                            popUpTo(Routes.HOME) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { Text(tab.label) },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        }
    }
}
