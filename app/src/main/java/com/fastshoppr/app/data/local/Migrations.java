/*
 * FastShoppr
 *
 * Copyright (c) 2026 Hardy Cherry. All rights reserved.
 *
 * This source code is made available for viewing only.
 * No permission is granted to use, copy, modify, merge, publish,
 * distribute, sublicense, sell, or create derivative works from this
 * software, in whole or in part, for any purpose.
 */
package com.fastshoppr.app.data.local;

import androidx.annotation.NonNull;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

public final class Migrations {

  public static final Migration MIGRATION_1_2 =
      new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
          database.execSQL("DROP TABLE IF EXISTS `shell_placeholder`");

          database.execSQL(
              "CREATE TABLE IF NOT EXISTS `shopping_schedules` ("
                  + "`id` TEXT NOT NULL, "
                  + "`intervalValue` INTEGER NOT NULL, "
                  + "`intervalUnit` TEXT NOT NULL, "
                  + "`nextShoppingDate` TEXT NOT NULL, "
                  + "`isEnabled` INTEGER NOT NULL, "
                  + "`notifyOnCreate` INTEGER NOT NULL, "
                  + "`lastCreatedDate` TEXT, "
                  + "`createdAt` INTEGER NOT NULL, "
                  + "`updatedAt` INTEGER NOT NULL, "
                  + "PRIMARY KEY(`id`))");

          database.execSQL(
              "CREATE TABLE IF NOT EXISTS `stores` ("
                  + "`id` TEXT NOT NULL, "
                  + "`brand` TEXT NOT NULL, "
                  + "`name` TEXT NOT NULL, "
                  + "`addressLine` TEXT, "
                  + "`city` TEXT, "
                  + "`state` TEXT, "
                  + "`postalCode` TEXT, "
                  + "`latitude` REAL, "
                  + "`longitude` REAL, "
                  + "`isCustom` INTEGER NOT NULL, "
                  + "`isDefault` INTEGER NOT NULL, "
                  + "`isArchived` INTEGER NOT NULL, "
                  + "`hoursJson` TEXT, "
                  + "`createdAt` INTEGER NOT NULL, "
                  + "`updatedAt` INTEGER NOT NULL, "
                  + "PRIMARY KEY(`id`))");

          database.execSQL(
              "CREATE TABLE IF NOT EXISTS `shopping_lists` ("
                  + "`id` TEXT NOT NULL, "
                  + "`name` TEXT NOT NULL, "
                  + "`shoppingDate` TEXT NOT NULL, "
                  + "`scheduleId` TEXT, "
                  + "`isAutoCreated` INTEGER NOT NULL, "
                  + "`isArchived` INTEGER NOT NULL, "
                  + "`deletedAt` INTEGER, "
                  + "`createdAt` INTEGER NOT NULL, "
                  + "`updatedAt` INTEGER NOT NULL, "
                  + "PRIMARY KEY(`id`), "
                  + "FOREIGN KEY(`scheduleId`) REFERENCES `shopping_schedules`(`id`) "
                  + "ON UPDATE NO ACTION ON DELETE SET NULL )");

          database.execSQL(
              "CREATE TABLE IF NOT EXISTS `list_items` ("
                  + "`id` TEXT NOT NULL, "
                  + "`listId` TEXT NOT NULL, "
                  + "`storeId` TEXT NOT NULL, "
                  + "`rawText` TEXT NOT NULL, "
                  + "`displayName` TEXT NOT NULL, "
                  + "`normalizedText` TEXT NOT NULL, "
                  + "`quantity` TEXT, "
                  + "`targetDate` TEXT NOT NULL, "
                  + "`aisle` TEXT, "
                  + "`bay` TEXT, "
                  + "`matchedProductName` TEXT, "
                  + "`matchedProductUrl` TEXT, "
                  + "`matchConfidence` REAL, "
                  + "`lookupStatus` TEXT NOT NULL, "
                  + "`lookupSource` TEXT, "
                  + "`lookupError` TEXT, "
                  + "`source` TEXT NOT NULL, "
                  + "`isChecked` INTEGER NOT NULL, "
                  + "`sortPosition` INTEGER NOT NULL, "
                  + "`deletedAt` INTEGER, "
                  + "`createdAt` INTEGER NOT NULL, "
                  + "`updatedAt` INTEGER NOT NULL, "
                  + "PRIMARY KEY(`id`), "
                  + "FOREIGN KEY(`listId`) REFERENCES `shopping_lists`(`id`) "
                  + "ON UPDATE NO ACTION ON DELETE CASCADE , "
                  + "FOREIGN KEY(`storeId`) REFERENCES `stores`(`id`) "
                  + "ON UPDATE NO ACTION ON DELETE RESTRICT )");

          database.execSQL(
              "CREATE TABLE IF NOT EXISTS `capture_sessions` ("
                  + "`id` TEXT NOT NULL, "
                  + "`listId` TEXT NOT NULL, "
                  + "`source` TEXT NOT NULL, "
                  + "`imageUri` TEXT, "
                  + "`recognizedLinesJson` TEXT NOT NULL, "
                  + "`createdAt` INTEGER NOT NULL, "
                  + "`completedAt` INTEGER, "
                  + "`deletedAt` INTEGER, "
                  + "PRIMARY KEY(`id`), "
                  + "FOREIGN KEY(`listId`) REFERENCES `shopping_lists`(`id`) "
                  + "ON UPDATE NO ACTION ON DELETE CASCADE )");

          database.execSQL(
              "CREATE TABLE IF NOT EXISTS `aisle_cache` ("
                  + "`id` TEXT NOT NULL, "
                  + "`storeId` TEXT NOT NULL, "
                  + "`normalizedQuery` TEXT NOT NULL, "
                  + "`aisle` TEXT, "
                  + "`bay` TEXT, "
                  + "`matchedProductName` TEXT, "
                  + "`matchedProductUrl` TEXT, "
                  + "`confidence` REAL, "
                  + "`source` TEXT NOT NULL, "
                  + "`fetchedAt` INTEGER NOT NULL, "
                  + "`expiresAt` INTEGER NOT NULL, "
                  + "PRIMARY KEY(`id`), "
                  + "FOREIGN KEY(`storeId`) REFERENCES `stores`(`id`) "
                  + "ON UPDATE NO ACTION ON DELETE RESTRICT )");

          database.execSQL("CREATE INDEX IF NOT EXISTS `index_stores_brand` ON `stores` (`brand`)");
          database.execSQL(
              "CREATE INDEX IF NOT EXISTS `index_shopping_lists_shoppingDate` "
                  + "ON `shopping_lists` (`shoppingDate`)");
          database.execSQL(
              "CREATE INDEX IF NOT EXISTS `index_shopping_lists_scheduleId` "
                  + "ON `shopping_lists` (`scheduleId`)");
          database.execSQL(
              "CREATE INDEX IF NOT EXISTS `index_shopping_lists_isArchived` "
                  + "ON `shopping_lists` (`isArchived`)");
          database.execSQL(
              "CREATE INDEX IF NOT EXISTS `index_shopping_lists_deletedAt` "
                  + "ON `shopping_lists` (`deletedAt`)");
          database.execSQL(
              "CREATE INDEX IF NOT EXISTS `index_list_items_listId` "
                  + "ON `list_items` (`listId`)");
          database.execSQL(
              "CREATE INDEX IF NOT EXISTS `index_list_items_storeId` "
                  + "ON `list_items` (`storeId`)");
          database.execSQL(
              "CREATE INDEX IF NOT EXISTS `index_list_items_targetDate` "
                  + "ON `list_items` (`targetDate`)");
          database.execSQL(
              "CREATE INDEX IF NOT EXISTS `index_list_items_lookupStatus` "
                  + "ON `list_items` (`lookupStatus`)");
          database.execSQL(
              "CREATE INDEX IF NOT EXISTS `index_list_items_deletedAt` "
                  + "ON `list_items` (`deletedAt`)");
          database.execSQL(
              "CREATE INDEX IF NOT EXISTS `index_capture_sessions_listId` "
                  + "ON `capture_sessions` (`listId`)");
          database.execSQL(
              "CREATE INDEX IF NOT EXISTS `index_capture_sessions_deletedAt` "
                  + "ON `capture_sessions` (`deletedAt`)");
          database.execSQL(
              "CREATE UNIQUE INDEX IF NOT EXISTS "
                  + "`index_aisle_cache_storeId_normalizedQuery` "
                  + "ON `aisle_cache` (`storeId`, `normalizedQuery`)");
        }
      };

  public static final Migration MIGRATION_2_3 =
      new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
          database.execSQL("ALTER TABLE `list_items` ADD COLUMN `matchCandidatesJson` TEXT");
        }
      };

  public static final Migration MIGRATION_3_4 =
      new Migration(3, 4) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
          database.execSQL(
              "CREATE INDEX IF NOT EXISTS `index_list_items_list_deleted_sort` "
                  + "ON `list_items` (`listId`, `deletedAt`, `sortPosition`)");
          database.execSQL(
              "CREATE INDEX IF NOT EXISTS `index_list_items_list_deleted_store_sort` "
                  + "ON `list_items` (`listId`, `deletedAt`, `storeId`, `sortPosition`)");
        }
      };

  public static final Migration MIGRATION_4_5 =
      new Migration(4, 5) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
          // The removed chain is converted instead of deleted so existing list items keep a
          // readable store reference under the RESTRICT foreign key.
          database.execSQL(
              "UPDATE `stores` SET `brand` = 'CUSTOM', `name` = 'Removed store', "
                  + "`isCustom` = 1, `isDefault` = 0, `isArchived` = 1 "
                  + "WHERE `brand` = 'MACYS'");
          database.execSQL(
              "DELETE FROM `aisle_cache` WHERE `storeId` = "
                  + "'d6d7e4f5-6a7b-4c8d-9e0f-1a2b3c4d5e6f'");
        }
      };

  public static final Migration MIGRATION_5_6 =
      new Migration(5, 6) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
          database.execSQL("ALTER TABLE `stores` DROP COLUMN `hoursJson`");
        }
      };

  public static final Migration MIGRATION_6_7 =
      new Migration(6, 7) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
          // Target was removed after live checks showed no public aisle. Convert the row so
          // existing list items keep a valid store reference, then drop its stale cache.
          database.execSQL(
              "DELETE FROM `aisle_cache` WHERE `storeId` IN "
                  + "(SELECT `id` FROM `stores` WHERE `brand` = 'TARGET')");
          database.execSQL(
              "UPDATE `stores` SET `brand` = 'CUSTOM', `name` = 'Removed store', "
                  + "`isCustom` = 1, `isDefault` = 0, `isArchived` = 1 "
                  + "WHERE `brand` = 'TARGET'");
        }
      };

  public static final Migration MIGRATION_7_8 =
      new Migration(7, 8) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
          database.execSQL("ALTER TABLE `stores` ADD COLUMN `deletedAt` INTEGER");
          database.execSQL(
              "CREATE TABLE IF NOT EXISTS `aisle_signs` ("
                  + "`id` TEXT NOT NULL, "
                  + "`storeId` TEXT NOT NULL, "
                  + "`rawOcrText` TEXT NOT NULL, "
                  + "`normalizedTokensJson` TEXT NOT NULL, "
                  + "`aisle` TEXT NOT NULL, "
                  + "`bay` TEXT, "
                  + "`confidence` REAL NOT NULL, "
                  + "`createdAt` INTEGER NOT NULL, "
                  + "`updatedAt` INTEGER NOT NULL, "
                  + "`deletedAt` INTEGER, "
                  + "PRIMARY KEY(`id`), "
                  + "FOREIGN KEY(`storeId`) REFERENCES `stores`(`id`) "
                  + "ON UPDATE NO ACTION ON DELETE RESTRICT)");
          database.execSQL(
              "CREATE INDEX IF NOT EXISTS `index_aisle_signs_storeId_deletedAt_aisle` "
                  + "ON `aisle_signs` (`storeId`, `deletedAt`, `aisle`)");
        }
      };

  public static final Migration MIGRATION_8_9 =
      new Migration(8, 9) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
          database.execSQL(
              "CREATE TABLE IF NOT EXISTS `rejected_lookup_results` ("
                  + "`id` TEXT NOT NULL, "
                  + "`storeId` TEXT NOT NULL, "
                  + "`normalizedQuery` TEXT NOT NULL, "
                  + "`fingerprint` TEXT NOT NULL, "
                  + "`rejectedAt` INTEGER NOT NULL, "
                  + "`expiresAt` INTEGER NOT NULL, "
                  + "`deletedAt` INTEGER, "
                  + "PRIMARY KEY(`id`), "
                  + "FOREIGN KEY(`storeId`) REFERENCES `stores`(`id`) "
                  + "ON UPDATE NO ACTION ON DELETE RESTRICT)");
          database.execSQL(
              "CREATE UNIQUE INDEX IF NOT EXISTS "
                  + "`index_rejected_lookup_results_storeId_normalizedQuery_fingerprint` "
                  + "ON `rejected_lookup_results` (`storeId`, `normalizedQuery`, `fingerprint`)");
          database.execSQL(
              "CREATE INDEX IF NOT EXISTS "
                  + "`index_rejected_lookup_results_storeId_normalizedQuery_deletedAt_expiresAt_rejectedAt` "
                  + "ON `rejected_lookup_results` "
                  + "(`storeId`, `normalizedQuery`, `deletedAt`, `expiresAt`, `rejectedAt`)");
          database.execSQL(
              "CREATE INDEX IF NOT EXISTS "
                  + "`index_rejected_lookup_results_expiresAt` "
                  + "ON `rejected_lookup_results` (`expiresAt`)");
        }
      };

  private Migrations() {}
}
