package com.bhangarkhata.app.data

import com.bhangarkhata.app.domain.CategoryKind
import com.bhangarkhata.database.entity.CategoryEntity

/**
 * The grades a Marathwada yard deals in. Keywords are the spoken forms people actually use at
 * the kata, in English, Marathi, Hindi and Urdu; the voice parser matches against them.
 */
internal val defaultCategories: List<CategoryEntity> = listOf(
    cat("jada", "Jada (Heavy)", "जाडा", "जाड़ा", CategoryKind.FERROUS, 1,
        "jada,jaada,jaada,heavy,hms,जाडा,जाड़ा,जाडे,जड,جاڑا,جاڑے,جڑا", "جاڑا"),
    cat("katran", "Katran (Cuttings)", "कतरण", "कतरन", CategoryKind.FERROUS, 2,
        "katran,katarn,katran,cutting,cuttings,कतरण,कतरन,कत्रन,کترن,کترنا", "کترن"),
    cat("patra", "Patra (Sheet)", "पत्रा", "पत्रा", CategoryKind.FERROUS, 3,
        "patra,patre,patara,sheet,tin,पत्रा,पत्रे,पतरा,टीन,پترا,پترے,ٹین", "پترا"),
    cat("commercial", "Commercial (Mixed)", "कमर्शियल", "कमर्शियल", CategoryKind.FERROUS, 4,
        "commercial,comercial,mixed,mix,कमर्शियल,कमर्शिअल,मिक्स,کمرشل,مکس", "کمرشل"),
    cat("casting", "Casting (Beed)", "बीड", "कास्टिंग", CategoryKind.FERROUS, 5,
        "casting,cast,beed,bid,बीड,कास्टिंग,ढलाई,کاسٹنگ,بیڑ", "کاسٹنگ"),
    cat("engine", "Engine", "इंजिन", "इंजन", CategoryKind.PART, 10,
        "engine,injan,injin,इंजिन,इंजन,انجن", "انجن"),
    cat("motor", "Motor", "मोटर", "मोटर", CategoryKind.PART, 11,
        "motor,motar,मोटर,मोटार,موٹر", "موٹر"),
    cat("pump", "Pump", "पंप", "पंप", CategoryKind.PART, 12,
        "pump,pamp,पंप,पम्प,پمپ", "پمپ"),
    cat("bearing", "Bearing", "बेअरिंग", "बेयरिंग", CategoryKind.PART, 13,
        "bearing,bering,bearings,बेअरिंग,बेयरिंग,बियरिंग,बेरिंग,بیئرنگ,بیرنگ", "بیئرنگ"),
    cat("copper", "Copper", "तांबे", "तांबा", CategoryKind.NON_FERROUS, 20,
        "copper,tamba,tambe,tamba,तांबे,तांबा,ताम्बा,تانبا,تانبے", "تانبا"),
    cat("brass", "Brass", "पितळ", "पीतल", CategoryKind.NON_FERROUS, 21,
        "brass,pital,pitaal,पितळ,पीतल,पितल,پیتل", "پیتل"),
    cat("aluminium", "Aluminium", "ॲल्युमिनियम", "एल्युमिनियम", CategoryKind.NON_FERROUS, 22,
        "aluminium,aluminum,alu,aluminiam,अल्युमिनियम,ॲल्युमिनियम,एल्युमिनियम,एल्यूमीनियम,ایلومینیم,المونیم", "ایلومینیم")
)

private fun cat(
    id: String,
    en: String,
    mr: String,
    hi: String,
    kind: CategoryKind,
    order: Int,
    keywords: String,
    ur: String
) = CategoryEntity(
    id = id,
    nameEn = en,
    nameMr = mr,
    nameHi = hi,
    kind = kind.name,
    sortOrder = order,
    keywords = keywords,
    nameUr = ur
)
