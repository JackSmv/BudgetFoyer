package com.foyer.budget.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Category::class, SubCategory::class, Member::class, Transaction::class, Budget::class, OutboxEntry::class, SectionCap::class,
        Project::class, ProjectEntry::class],
    version = 13,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun memberDao(): MemberDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun outboxDao(): OutboxDao
    abstract fun sectionCapDao(): SectionCapDao
    abstract fun projectDao(): ProjectDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "budget_foyer.db")
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13)
                // v1 was only a prototype: start again from an empty database.
                .fallbackToDestructiveMigrationFrom(dropAllTables = true, 1)
                .addCallback(SeedCallback)
                .build()
    }

    /** Inserts the default categories when the database is empty. */
    private object SeedCallback : Callback() {
        override fun onOpen(db: SupportSQLiteDatabase) {
            val empty = db.query("SELECT (SELECT COUNT(*) FROM categories) + (SELECT COUNT(*) FROM transactions)")
                .use { it.moveToFirst() && it.getLong(0) == 0L }
            if (empty) DefaultCatalog.insert(db)
        }
    }
}

/**
 * v2 -> v3: global identifiers, traceability (date + device) and sync queue.
 * Default items get the same identifiers as on a fresh install.
 */
val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val randomUid = "lower(hex(randomblob(16)))"
        for (table in listOf("categories", "sub_categories", "members", "transactions")) {
            db.execSQL("ALTER TABLE `$table` ADD COLUMN `uid` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `$table` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `$table` ADD COLUMN `updatedBy` TEXT")
        }
        db.execSQL("ALTER TABLE `budgets` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `budgets` ADD COLUMN `updatedBy` TEXT")

        db.execSQL(
            "UPDATE categories SET uid = CASE WHEN id <= ${DefaultCatalog.SEEDED_CATEGORIES} " +
                "THEN 'seed-cat-' || id ELSE $randomUid END"
        )
        db.execSQL(
            "UPDATE sub_categories SET uid = CASE WHEN id <= ${DefaultCatalog.SEEDED_SUBS} " +
                "THEN 'seed-sub-' || id ELSE $randomUid END"
        )
        db.execSQL("UPDATE members SET uid = $randomUid")
        db.execSQL("UPDATE transactions SET uid = $randomUid")

        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_categories_uid` ON `categories` (`uid`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sub_categories_uid` ON `sub_categories` (`uid`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_members_uid` ON `members` (`uid`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_transactions_uid` ON `transactions` (`uid`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `sync_outbox` (`entity` TEXT NOT NULL, `uid` TEXT NOT NULL, " +
                "`op` TEXT NOT NULL, `queuedAt` INTEGER NOT NULL, PRIMARY KEY(`entity`, `uid`))"
        )
    }
}

/** v3 -> v4: draft transactions. */
val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `transactions` ADD COLUMN `draft` INTEGER NOT NULL DEFAULT 0")
    }
}

/** v4 -> v5: budget descriptions, sync conflict detection and tracking. */
val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        for (table in listOf("transactions", "budgets")) {
            db.execSQL("ALTER TABLE `$table` ADD COLUMN `syncRev` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `$table` ADD COLUMN `conflictCount` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `$table` ADD COLUMN `conflictDetails` TEXT")
        }
        db.execSQL("ALTER TABLE `budgets` ADD COLUMN `description` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `sync_outbox` ADD COLUMN `baseRev` INTEGER NOT NULL DEFAULT 0")
    }
}

/** v5 -> v6: category icons (default icons for the original categories). */
val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `categories` ADD COLUMN `icon` TEXT NOT NULL DEFAULT ''")
        DefaultCatalog.defaultIcons.forEachIndexed { i, icon ->
            db.execSQL("UPDATE categories SET icon = ? WHERE uid = ? AND icon = ''", arrayOf<Any>(icon, "seed-cat-${i + 1}"))
        }
    }
}

/** v6 -> v7: sub-categories flagged as savings. */
val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `sub_categories` ADD COLUMN `isSavings` INTEGER NOT NULL DEFAULT 0")
    }
}

/** v7 -> v8: expenses paid from savings. */
val MIGRATION_7_8 = object : androidx.room.migration.Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `transactions` ADD COLUMN `savingsSubId` INTEGER")
    }
}

/** v8 -> v9: budgets entered as a quantity (unit price × quantity). */
val MIGRATION_8_9 = object : androidx.room.migration.Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `budgets` ADD COLUMN `unitPriceCents` INTEGER")
        db.execSQL("ALTER TABLE `budgets` ADD COLUMN `quantity` REAL")
    }
}

/** v9 -> v10: due date of a budget (payment reminders). */
val MIGRATION_9_10 = object : androidx.room.migration.Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `budgets` ADD COLUMN `dueDate` INTEGER")
    }
}

/** v10 -> v11: savings categories and section caps of Budgets. */
val MIGRATION_10_11 = object : androidx.room.migration.Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `categories` ADD COLUMN `isSavings` INTEGER NOT NULL DEFAULT 0")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `section_caps` (`yearMonth` TEXT NOT NULL, `section` TEXT NOT NULL, " +
                "`mode` TEXT NOT NULL, `amountCents` INTEGER, `percent` REAL, `updatedAt` INTEGER NOT NULL DEFAULT 0, " +
                "`updatedBy` TEXT, PRIMARY KEY(`yearMonth`, `section`))"
        )
    }
}

/** v11 -> v12: projects and their ledgers (fundings and expenses). */
val MIGRATION_11_12 = object : androidx.room.migration.Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `projects` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`targetCents` INTEGER NOT NULL, `note` TEXT NOT NULL, `closed` INTEGER NOT NULL, `uid` TEXT NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL, `updatedBy` TEXT)"
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_projects_uid` ON `projects` (`uid`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `project_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`projectId` INTEGER NOT NULL, `type` TEXT NOT NULL, `amountCents` INTEGER NOT NULL, `date` INTEGER NOT NULL, " +
                "`label` TEXT NOT NULL, `savingsSubId` INTEGER, `sourceName` TEXT NOT NULL, `uid` TEXT NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL, `updatedBy` TEXT, " +
                "FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                "FOREIGN KEY(`savingsSubId`) REFERENCES `sub_categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_entries_projectId` ON `project_entries` (`projectId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_entries_savingsSubId` ON `project_entries` (`savingsSubId`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_project_entries_uid` ON `project_entries` (`uid`)")
    }
}

/** v12 -> v13: project icons. */
val MIGRATION_12_13 = object : androidx.room.migration.Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `projects` ADD COLUMN `icon` TEXT NOT NULL DEFAULT ''")
    }
}

internal object DefaultCatalog {
    private class Seed(val name: String, val kind: CategoryKind, val color: Long, val subs: List<String>)

    /** Icons of the original categories, in order (seed-cat-1 … seed-cat-13). */
    val defaultIcons = listOf(
        "home", "restaurant", "car", "cleaning", "family", "phone", "health", "savings",
        "cart", "celebration", "warning", "payments", "gift",
    )

    private val seeds = listOf(
        // Fixed expenses
        Seed("Logement & énergie", CategoryKind.FIXED, 0xFF5B7C99, listOf("Loyer", "Électricité", "Gaz")),
        Seed("Alimentation", CategoryKind.FIXED, 0xFFF2C14E, listOf("Repas journalier", "Repas Dimanche", "Collation")),
        Seed("Transport", CategoryKind.FIXED, 0xFF8FB3C9, listOf("Frais bus", "Essence moto", "Vidange moto", "Parking mensuel", "Gasoil voiture")),
        Seed("Maison & personnel", CategoryKind.FIXED, 0xFFE59F52, listOf("Lessive", "Major d'homme")),
        Seed("Famille & dons", CategoryKind.FIXED, 0xFF7A9E87, listOf("Offrande", "Allocation Neny")),
        Seed("Communication", CategoryKind.FIXED, 0xFF3E5C76, listOf("Crédit téléphonie", "Abonnement Starlink")),
        Seed("Santé & soins", CategoryKind.FIXED, 0xFFC97B63, listOf("Santé", "Skin care")),
        Seed("Épargne & réserves", CategoryKind.FIXED, 0xFF9C89B8, listOf("Épargne", "Provision", "Marges mensuelles")),
        // Variable expenses
        Seed("Courses & achats", CategoryKind.VARIABLE, 0xFFD9B44A, listOf("Courses", "Vêtements", "Équipement maison")),
        Seed("Loisirs & sorties", CategoryKind.VARIABLE, 0xFF6FA3A0, listOf("Sorties", "Restaurant", "Vacances")),
        Seed("Imprévus", CategoryKind.VARIABLE, 0xFFB5838D, listOf("Réparations", "Divers")),
        // Income
        Seed("Salaires", CategoryKind.INCOME, 0xFF4E8F72, listOf("Salaire 1", "Salaire 2")),
        Seed("Autres revenus", CategoryKind.INCOME, 0xFF8D9AA8, listOf("Primes", "Revenus divers")),
    )

    /**
     * Default items have fixed identifiers ("seed-cat-1", "seed-sub-1"…),
     * identical on every phone: they are therefore never duplicated by sync.
     */
    fun insert(db: SupportSQLiteDatabase) {
        var subId = 0L
        seeds.forEachIndexed { i, seed ->
            val id = i + 1L
            db.execSQL(
                "INSERT INTO categories (id, name, kind, colorArgb, position, uid, icon) VALUES (?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any>(id, seed.name, seed.kind.name, seed.color, i, "seed-cat-$id", defaultIcons[i]),
            )
            seed.subs.forEachIndexed { j, sub ->
                subId++
                db.execSQL(
                    "INSERT INTO sub_categories (id, categoryId, name, position, uid) VALUES (?, ?, ?, ?, ?)",
                    arrayOf<Any>(subId, id, sub, j, "seed-sub-$subId"),
                )
            }
        }
    }

    const val SEEDED_CATEGORIES = 13
    const val SEEDED_SUBS = 34
}
