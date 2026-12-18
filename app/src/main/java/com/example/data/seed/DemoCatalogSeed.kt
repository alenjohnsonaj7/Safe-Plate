package com.example.data.seed

import com.example.data.model.Allergen
import com.example.data.model.IngredientFlag
import com.example.data.model.NutritionInfo

data class SeedIngredient(
    val id: String,
    val name: String,
    val aliases: List<String> = emptyList(),
    val allergens: List<Allergen> = emptyList(),
    val flags: List<IngredientFlag> = emptyList(),
)

data class SeedMenuItem(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val priceINR: Double,
    val ingredientIds: List<String>,
    val nutrition: NutritionInfo,
    val ingredientsComplete: Boolean = true,
)

/**
 * Deterministic demo catalog (45 ingredients, 21 Kerala & South Indian dishes).
 * All nutrition values are marked as estimated (demo values, not lab-verified).
 * Includes dishes with incomplete ingredient lists or unknown nutrition fields
 * to exercise SafePlate's UNVERIFIED safety verdict.
 */
object DemoCatalogSeed {

    val ingredients: List<SeedIngredient> = listOf(
        // Grains & flours
        SeedIngredient("ing_rice_flour", "Rice flour", listOf("arippodi", "pachari podi")),
        SeedIngredient("ing_matta_rice", "Kerala matta rice", listOf("red rice", "kuthari", "rosematta")),
        SeedIngredient("ing_basmati_rice", "Basmati rice", listOf("long grain rice", "biryani rice")),
        SeedIngredient("ing_wheat_flour", "Whole wheat flour", listOf("atta", "gothambu podi"), listOf(Allergen.GLUTEN)),
        SeedIngredient("ing_maida", "Refined wheat flour", listOf("maida", "all-purpose flour", "white flour"), listOf(Allergen.GLUTEN)),

        // Lentils & legumes
        SeedIngredient("ing_black_chickpeas", "Black chickpeas", listOf("kadala", "kala chana")),
        SeedIngredient("ing_urad_dal", "Urad dal", listOf("uzhunnu", "black gram")),
        SeedIngredient("ing_toor_dal", "Toor dal", listOf("thuvara parippu", "pigeon pea")),
        SeedIngredient("ing_chana_dal", "Chana dal", listOf("kadala parippu", "split bengal gram")),

        // Dairy & eggs
        SeedIngredient("ing_milk", "Milk", listOf("paal", "cow milk", "dairy milk"), listOf(Allergen.MILK), listOf(IngredientFlag.ANIMAL_PRODUCT)),
        SeedIngredient("ing_curd", "Curd", listOf("yogurt", "yoghurt", "thairu", "dahi"), listOf(Allergen.MILK), listOf(IngredientFlag.ANIMAL_PRODUCT)),
        SeedIngredient("ing_ghee", "Ghee", listOf("clarified butter", "ney", "neyyu"), listOf(Allergen.MILK), listOf(IngredientFlag.ANIMAL_PRODUCT)),
        SeedIngredient("ing_butter", "Butter", listOf("venna", "unsalted butter", "salted butter"), listOf(Allergen.MILK), listOf(IngredientFlag.ANIMAL_PRODUCT)),
        SeedIngredient("ing_paneer", "Paneer", listOf("cottage cheese", "indian cheese"), listOf(Allergen.MILK), listOf(IngredientFlag.ANIMAL_PRODUCT)),
        SeedIngredient("ing_egg", "Egg", listOf("mutta", "hen egg"), listOf(Allergen.EGG), listOf(IngredientFlag.ANIMAL_PRODUCT)),

        // Meat, fish & shellfish
        SeedIngredient("ing_chicken", "Chicken", listOf("kozhi", "poultry"), emptyList(), listOf(IngredientFlag.MEAT)),
        SeedIngredient("ing_beef", "Beef", listOf("pothu", "erachi"), emptyList(), listOf(IngredientFlag.MEAT, IngredientFlag.BEEF)),
        SeedIngredient("ing_pork", "Pork", listOf("panni erachi"), emptyList(), listOf(IngredientFlag.MEAT, IngredientFlag.PORK)),
        SeedIngredient("ing_king_fish", "King fish", listOf("seer fish", "neymeen", "meen", "fish"), listOf(Allergen.FISH), listOf(IngredientFlag.MEAT)),
        SeedIngredient("ing_prawns", "Prawns", listOf("shrimp", "chemmeen", "konju"), listOf(Allergen.SHELLFISH), listOf(IngredientFlag.MEAT)),

        // Nuts, seeds & oils
        SeedIngredient("ing_peanut", "Peanut", listOf("groundnut", "kappalandi", "nilakkadala"), listOf(Allergen.PEANUT)),
        SeedIngredient("ing_cashew", "Cashew nut", listOf("kaju", "kasuvandi", "andiparippu"), listOf(Allergen.TREE_NUT)),
        SeedIngredient("ing_grated_coconut", "Grated coconut", listOf("thenga", "fresh coconut")),
        SeedIngredient("ing_coconut_milk", "Coconut milk", listOf("thenga paal")),
        SeedIngredient("ing_coconut_oil", "Coconut oil", listOf("velichenna")),
        SeedIngredient("ing_sesame_oil", "Sesame oil", listOf("gingelly oil", "til oil", "nallenna"), listOf(Allergen.SESAME)),

        // Condiments & seasonings
        SeedIngredient("ing_soy_sauce", "Soy sauce", listOf("soya sauce", "shoyu"), listOf(Allergen.SOY, Allergen.GLUTEN)),
        SeedIngredient("ing_mustard_seeds", "Mustard seeds", listOf("kadugu", "rai"), listOf(Allergen.MUSTARD)),
        SeedIngredient("ing_kokum", "Malabar tamarind", listOf("kudampuli", "kokum")),
        SeedIngredient("ing_jaggery", "Jaggery", listOf("sharkkara", "gur", "palm jaggery")),
        SeedIngredient("ing_sugar", "Sugar", listOf("panchasara", "white sugar")),
        SeedIngredient("ing_salt", "Salt", listOf("uppu", "table salt")),
        SeedIngredient("ing_yeast", "Active dry yeast", listOf("baker's yeast")),

        // Vegetables & aromatics
        SeedIngredient("ing_onion", "Onion", listOf("savala", "red onion")),
        SeedIngredient("ing_shallots", "Shallots", listOf("cheriya ulli", "sambar onion")),
        SeedIngredient("ing_tomato", "Tomato", listOf("thakkali")),
        SeedIngredient("ing_potato", "Potato", listOf("urulakizhangu", "aloo")),
        SeedIngredient("ing_carrot", "Carrot", listOf("gajar")),
        SeedIngredient("ing_drumstick", "Drumstick", listOf("muringakka", "moringa pod")),
        SeedIngredient("ing_ginger_garlic", "Ginger & garlic", listOf("inji", "veluthulli")),
        SeedIngredient("ing_green_chili", "Green chili", listOf("pachamulaku")),
        SeedIngredient("ing_curry_leaves", "Curry leaves", listOf("kariveppila")),

        // Spices & tea
        SeedIngredient("ing_spices_kerala", "Kerala spice blend", listOf("turmeric", "chili powder", "coriander", "black pepper", "garam masala", "fenugreek", "cumin")),
        SeedIngredient("ing_cardamom", "Cardamom", listOf("elakka", "elaichi")),
        SeedIngredient("ing_black_tea_lemon", "Black tea & lemon", listOf("chaya podi", "naranga", "lime")),
    )

    val menuItems: List<SeedMenuItem> = listOf(
        // Breakfast
        SeedMenuItem(
            id = "dish_appam",
            name = "Appam (2 pcs)",
            description = "Lacy fermented rice hoppers with soft coconut-scented centres.",
            category = "Breakfast",
            priceINR = 60.0,
            ingredientIds = listOf("ing_rice_flour", "ing_coconut_milk", "ing_yeast", "ing_sugar", "ing_salt"),
            nutrition = NutritionInfo(calories = 190.0, sugarG = 3.0, carbsG = 38.0, sodiumMg = 240.0, satFatG = 2.0, proteinG = 3.5, estimated = true),
        ),
        SeedMenuItem(
            id = "dish_puttu",
            name = "Puttu",
            description = "Steamed cylindrical rice flour cake layered with freshly grated coconut.",
            category = "Breakfast",
            priceINR = 55.0,
            ingredientIds = listOf("ing_rice_flour", "ing_grated_coconut", "ing_salt"),
            nutrition = NutritionInfo(calories = 260.0, sugarG = 1.5, carbsG = 48.0, sodiumMg = 190.0, satFatG = 4.2, proteinG = 4.5, estimated = true),
        ),
        SeedMenuItem(
            id = "dish_idiyappam",
            name = "Idiyappam (3 pcs)",
            description = "Delicate steamed rice string hoppers lightly tossed with coconut.",
            category = "Breakfast",
            priceINR = 60.0,
            ingredientIds = listOf("ing_rice_flour", "ing_grated_coconut", "ing_coconut_oil", "ing_salt"),
            nutrition = NutritionInfo(calories = 210.0, sugarG = 1.0, carbsG = 42.0, sodiumMg = 170.0, satFatG = 2.5, proteinG = 3.2, estimated = true),
        ),
        SeedMenuItem(
            id = "dish_kerala_parotta",
            name = "Malabar Parotta (2 pcs)",
            description = "Flaky, layered griddled flatbread prepared with refined flour, egg, and milk.",
            category = "Breakfast",
            priceINR = 50.0,
            ingredientIds = listOf("ing_maida", "ing_egg", "ing_milk", "ing_sugar", "ing_coconut_oil", "ing_salt"),
            nutrition = NutritionInfo(calories = 460.0, sugarG = 4.0, carbsG = 66.0, sodiumMg = 520.0, satFatG = 9.0, proteinG = 9.5, estimated = true),
        ),
        SeedMenuItem(
            id = "dish_masala_dosa",
            name = "Ghee Masala Dosa",
            description = "Crisp fermented crepe roasted with ghee and filled with spiced mashed potato.",
            category = "Breakfast",
            priceINR = 110.0,
            ingredientIds = listOf("ing_rice_flour", "ing_urad_dal", "ing_potato", "ing_onion", "ing_mustard_seeds", "ing_curry_leaves", "ing_ghee", "ing_spices_kerala", "ing_salt"),
            nutrition = NutritionInfo(calories = 390.0, sugarG = 3.5, carbsG = 58.0, sodiumMg = 640.0, satFatG = 6.5, proteinG = 8.0, estimated = true),
        ),

        // Curries
        SeedMenuItem(
            id = "dish_kadala_curry",
            name = "Kadala Curry",
            description = "Traditional Kerala black chickpeas simmered in roasted coconut and spices.",
            category = "Curries",
            priceINR = 95.0,
            ingredientIds = listOf("ing_black_chickpeas", "ing_grated_coconut", "ing_onion", "ing_tomato", "ing_ginger_garlic", "ing_curry_leaves", "ing_mustard_seeds", "ing_spices_kerala", "ing_coconut_oil", "ing_salt"),
            nutrition = NutritionInfo(calories = 285.0, sugarG = 4.0, carbsG = 34.0, sodiumMg = 510.0, satFatG = 4.8, proteinG = 11.5, estimated = true),
        ),
        SeedMenuItem(
            id = "dish_fish_curry",
            name = "Kottayam Fish Curry",
            description = "Tangy red king fish curry slow-cooked with kudampuli in an earthen pot.",
            category = "Curries",
            priceINR = 220.0,
            ingredientIds = listOf("ing_king_fish", "ing_kokum", "ing_shallots", "ing_ginger_garlic", "ing_curry_leaves", "ing_mustard_seeds", "ing_spices_kerala", "ing_coconut_oil", "ing_salt"),
            nutrition = NutritionInfo(calories = 310.0, sugarG = 2.0, carbsG = 7.0, sodiumMg = 740.0, satFatG = 5.5, proteinG = 28.0, estimated = true),
        ),
        SeedMenuItem(
            id = "dish_veg_stew",
            name = "Kerala Vegetable Stew",
            description = "Mild, creamy coconut milk stew with tender potato, carrot, ginger, and curry leaves.",
            category = "Curries",
            priceINR = 125.0,
            ingredientIds = listOf("ing_potato", "ing_carrot", "ing_onion", "ing_coconut_milk", "ing_ginger_garlic", "ing_green_chili", "ing_curry_leaves", "ing_coconut_oil", "ing_salt"),
            nutrition = NutritionInfo(calories = 240.0, sugarG = 4.5, carbsG = 26.0, sodiumMg = 380.0, satFatG = 4.5, proteinG = 4.0, estimated = true),
        ),
        SeedMenuItem(
            id = "dish_avial",
            name = "Avial",
            description = "Mixed seasonal vegetables folded into coarse coconut, cumin, and tangy curd.",
            category = "Curries",
            priceINR = 115.0,
            ingredientIds = listOf("ing_drumstick", "ing_carrot", "ing_potato", "ing_grated_coconut", "ing_curd", "ing_green_chili", "ing_curry_leaves", "ing_spices_kerala", "ing_coconut_oil", "ing_salt"),
            nutrition = NutritionInfo(calories = 220.0, sugarG = 5.0, carbsG = 24.0, sodiumMg = 420.0, satFatG = 4.9, proteinG = 5.5, estimated = true),
        ),
        SeedMenuItem(
            id = "dish_beef_fry",
            name = "Nadan Beef Fry",
            description = "Slow-roasted Kerala beef tossed with black pepper, shallots, curry leaves, and coconut.",
            category = "Curries",
            priceINR = 260.0,
            ingredientIds = listOf("ing_beef", "ing_shallots", "ing_ginger_garlic", "ing_curry_leaves", "ing_grated_coconut", "ing_spices_kerala", "ing_coconut_oil", "ing_salt"),
            nutrition = NutritionInfo(calories = 490.0, sugarG = 2.0, carbsG = 9.0, sodiumMg = 1080.0, satFatG = 13.5, proteinG = 34.0, estimated = true),
        ),
        SeedMenuItem(
            id = "dish_pork_ulathiyathu",
            name = "Angamaly Pork Ulathiyathu",
            description = "Peppery dry-roasted pork finished with caramelized shallots and kudampuli.",
            category = "Curries",
            priceINR = 270.0,
            ingredientIds = listOf("ing_pork", "ing_kokum", "ing_shallots", "ing_ginger_garlic", "ing_curry_leaves", "ing_spices_kerala", "ing_coconut_oil", "ing_salt"),
            nutrition = NutritionInfo(calories = 520.0, sugarG = 1.5, carbsG = 6.0, sodiumMg = 1120.0, satFatG = 14.0, proteinG = 31.0, estimated = true),
        ),
        SeedMenuItem(
            id = "dish_prawn_roast",
            name = "Chemmeen Roast",
            description = "Juicy prawns seared in a thick masala of shallots, tomato, and crushed pepper.",
            category = "Curries",
            priceINR = 290.0,
            ingredientIds = listOf("ing_prawns", "ing_shallots", "ing_tomato", "ing_ginger_garlic", "ing_curry_leaves", "ing_spices_kerala", "ing_coconut_oil", "ing_salt"),
            nutrition = NutritionInfo(calories = 295.0, sugarG = 3.5, carbsG = 10.0, sodiumMg = 820.0, satFatG = 4.0, proteinG = 27.0, estimated = true),
        ),
        SeedMenuItem(
            id = "dish_paneer_butter_masala",
            name = "Paneer Butter Masala",
            description = "Soft paneer cubes simmered in a rich tomato, butter, and cashew gravy.",
            category = "Curries",
            priceINR = 195.0,
            ingredientIds = listOf("ing_paneer", "ing_butter", "ing_tomato", "ing_onion", "ing_cashew", "ing_ginger_garlic", "ing_spices_kerala", "ing_sugar", "ing_salt"),
            nutrition = NutritionInfo(calories = 460.0, sugarG = 8.5, carbsG = 19.0, sodiumMg = 890.0, satFatG = 12.5, proteinG = 18.0, estimated = true),
        ),
        SeedMenuItem(
            id = "dish_chef_special_bowl",
            name = "Chef's Special Curry Bowl",
            description = "Daily rotating spiced chicken curry. Full ingredient audit and nutrition pending.",
            category = "Curries",
            priceINR = 210.0,
            ingredientIds = listOf("ing_chicken", "ing_onion", "ing_tomato", "ing_spices_kerala"),
            nutrition = NutritionInfo(calories = 420.0, sugarG = null, carbsG = null, sodiumMg = null, satFatG = null, proteinG = null, estimated = true),
            ingredientsComplete = false,
        ),

        // Rice & Biryani
        SeedMenuItem(
            id = "dish_chicken_biryani",
            name = "Malabar Chicken Biryani",
            description = "Fragrant layered basmati rice and spiced chicken cooked with ghee, curd, and fried cashews.",
            category = "Rice & Biryani",
            priceINR = 240.0,
            ingredientIds = listOf("ing_basmati_rice", "ing_chicken", "ing_onion", "ing_tomato", "ing_curd", "ing_ghee", "ing_cashew", "ing_ginger_garlic", "ing_spices_kerala", "ing_cardamom", "ing_salt"),
            nutrition = NutritionInfo(calories = 640.0, sugarG = 4.0, carbsG = 72.0, sodiumMg = 940.0, satFatG = 11.0, proteinG = 29.0, estimated = true),
        ),
        SeedMenuItem(
            id = "dish_kerala_meals",
            name = "Kerala Mini Meals",
            description = "Steamed matta rice served with toor dal parippu curry, coconut, and curd.",
            category = "Rice & Biryani",
            priceINR = 165.0,
            ingredientIds = listOf("ing_matta_rice", "ing_toor_dal", "ing_grated_coconut", "ing_curd", "ing_mustard_seeds", "ing_curry_leaves", "ing_spices_kerala", "ing_coconut_oil", "ing_salt"),
            nutrition = NutritionInfo(calories = 510.0, sugarG = 3.0, carbsG = 78.0, sodiumMg = 780.0, satFatG = 4.6, proteinG = 14.0, estimated = true),
        ),
        SeedMenuItem(
            id = "dish_veg_fried_rice",
            name = "Veg Fried Rice",
            description = "Wok-tossed basmati rice with crunchy vegetables, soy sauce, and toasted sesame oil.",
            category = "Rice & Biryani",
            priceINR = 155.0,
            ingredientIds = listOf("ing_basmati_rice", "ing_carrot", "ing_onion", "ing_ginger_garlic", "ing_green_chili", "ing_soy_sauce", "ing_sesame_oil", "ing_spices_kerala", "ing_salt"),
            nutrition = NutritionInfo(calories = 430.0, sugarG = 3.5, carbsG = 68.0, sodiumMg = 1150.0, satFatG = 2.8, proteinG = 8.5, estimated = true),
        ),

        // Sides & Snacks
        SeedMenuItem(
            id = "dish_idli_peanut_chutney",
            name = "Idli with Peanut Chutney",
            description = "Soft steamed rice-lentil cakes paired with roasted peanut and green chili chutney.",
            category = "Sides & Snacks",
            priceINR = 85.0,
            ingredientIds = listOf("ing_rice_flour", "ing_urad_dal", "ing_peanut", "ing_green_chili", "ing_ginger_garlic", "ing_mustard_seeds", "ing_curry_leaves", "ing_coconut_oil", "ing_salt"),
            nutrition = NutritionInfo(calories = 320.0, sugarG = 2.5, carbsG = 46.0, sodiumMg = 410.0, satFatG = 3.0, proteinG = 11.0, estimated = true),
        ),
        SeedMenuItem(
            id = "dish_parippu_vada",
            name = "Parippu Vada (3 pcs)",
            description = "Crisp spiced chana dal fritters studded with shallots and curry leaves.",
            category = "Sides & Snacks",
            priceINR = 55.0,
            ingredientIds = listOf("ing_chana_dal", "ing_shallots", "ing_ginger_garlic", "ing_green_chili", "ing_curry_leaves", "ing_spices_kerala", "ing_coconut_oil", "ing_salt"),
            nutrition = NutritionInfo(calories = 290.0, sugarG = 2.0, carbsG = 30.0, sodiumMg = 470.0, satFatG = 6.0, proteinG = 10.0, estimated = true),
        ),

        // Desserts
        SeedMenuItem(
            id = "dish_ada_pradhaman",
            name = "Ada Pradhaman Payasam",
            description = "Festive Kerala dessert of rice ada simmered in rich jaggery, coconut milk, ghee, and cashews.",
            category = "Desserts",
            priceINR = 120.0,
            ingredientIds = listOf("ing_rice_flour", "ing_jaggery", "ing_coconut_milk", "ing_ghee", "ing_cashew", "ing_cardamom"),
            nutrition = NutritionInfo(calories = 440.0, sugarG = 38.0, carbsG = 82.0, sodiumMg = 65.0, satFatG = 8.5, proteinG = 4.0, estimated = true),
        ),

        // Beverages (complete ingredients, unknown sugar/carbs to demonstrate UNVERIFIED for diabetes)
        SeedMenuItem(
            id = "dish_sulaimani",
            name = "Malabar Sulaimani Tea",
            description = "Warm spiced black tea with cardamom, lemon, and jaggery. Sweetener nutrition pending.",
            category = "Beverages",
            priceINR = 35.0,
            ingredientIds = listOf("ing_black_tea_lemon", "ing_jaggery", "ing_cardamom"),
            nutrition = NutritionInfo(calories = 60.0, sugarG = null, carbsG = null, sodiumMg = 10.0, satFatG = 0.0, proteinG = 0.0, estimated = true),
            ingredientsComplete = true,
        ),
    )
}
