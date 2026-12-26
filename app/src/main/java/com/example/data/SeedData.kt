package com.example.data

object SeedData {
    fun buildMaterials(): List<RawMaterialEntity> = listOf(
        RawMaterialEntity(code = "MP-001", name = "Manteca de cacao refinada", unit = "g", stock = 1800.0, minStock = 1500.0, avgCost = 1.45),
        RawMaterialEntity(code = "MP-002", name = "Cacao en polvo alcalino", unit = "g", stock = 2400.0, minStock = 800.0, avgCost = 1.25),
        RawMaterialEntity(code = "MP-003", name = "Cobertura de leche 40%", unit = "g", stock = 3200.0, minStock = 1500.0, avgCost = 1.55),
        RawMaterialEntity(code = "MP-004", name = "Cobertura oscura 70%", unit = "g", stock = 1250.0, minStock = 2000.0, avgCost = 1.80),
        RawMaterialEntity(code = "MP-005", name = "Crema de leche fresca", unit = "ml", stock = 2500.0, minStock = 1000.0, avgCost = 0.85),
        RawMaterialEntity(code = "MP-006", name = "Glucosa líquida", unit = "g", stock = 1200.0, minStock = 400.0, avgCost = 0.90),
        RawMaterialEntity(code = "MP-007", name = "Ron añejo Santiago", unit = "ml", stock = 900.0, minStock = 300.0, avgCost = 1.95),
        RawMaterialEntity(code = "MP-008", name = "Nibs de cacao tostado", unit = "g", stock = 850.0, minStock = 300.0, avgCost = 2.20),
        RawMaterialEntity(code = "MP-009", name = "Polvo de oro comestible", unit = "g", stock = 24.0, minStock = 5.0, avgCost = 72.50),
        RawMaterialEntity(code = "MP-010", name = "Caja degustación kraft 12u", unit = "unidad", stock = 45.0, minStock = 15.0, avgCost = 58.00),
        RawMaterialEntity(code = "MP-011", name = "Avellana tostada", unit = "g", stock = 0.0, minStock = 500.0, avgCost = 2.40),
        RawMaterialEntity(code = "MP-012", name = "Azúcar refino", unit = "kg", stock = 12.0, minStock = 5.0, avgCost = 420.00),
        RawMaterialEntity(code = "MP-013", name = "Café espresso molido", unit = "g", stock = 1100.0, minStock = 400.0, avgCost = 1.35),
        RawMaterialEntity(code = "MP-014", name = "Naranja confitada artesanal", unit = "g", stock = 950.0, minStock = 300.0, avgCost = 1.60),
    )

    fun buildSuppliers(): List<SupplierEntity> = listOf(
        SupplierEntity(name = "Cacao del Oriente", contact = "Marta Pérez", phone = "+53 5241 8890"),
        SupplierEntity(name = "Distribuidora La Habana", contact = "Carlos Ruiz", phone = "+53 5312 4401"),
    )

    fun buildProducts(): List<FinishedProductEntity> = listOf(
        FinishedProductEntity(code = "PT-001", name = "Bombón de Avellana Clásico", stock = 64.0, avgCost = 45.21, salePrice = 95.00, active = true),
        FinishedProductEntity(code = "PT-002", name = "Tableta 70% Origen Baracoa", stock = 42.0, avgCost = 85.00, salePrice = 180.00, active = true),
        FinishedProductEntity(code = "PT-003", name = "Trufa de Ron Añejo", stock = 55.0, avgCost = 32.00, salePrice = 65.00, active = true),
        FinishedProductEntity(code = "PT-004", name = "Bombón de Naranja Confitada", stock = 18.0, avgCost = 38.00, salePrice = 82.00, active = true),
        FinishedProductEntity(code = "PT-005", name = "Caja Degustación 12 Piezas", stock = 15.0, avgCost = 439.77, salePrice = 920.00, active = true),
        FinishedProductEntity(code = "PT-006", name = "Tableta Leche y Sal Marina", stock = 0.0, avgCost = 72.00, salePrice = 145.00, active = false),
        FinishedProductEntity(code = "PT-007", name = "Trufa de Café Tostado", stock = 14.0, avgCost = 34.50, salePrice = 70.00, active = true),
        FinishedProductEntity(code = "PT-008", name = "Roca Crujiente de Nibs", stock = 8.0, avgCost = 48.00, salePrice = 105.00, active = true),
    )

    suspend fun populateIfEmpty(db: ChocoTiendaDatabase) {
        if (db.rawMaterialDao().count() > 0) return

        val materials = buildMaterials()
        val materialIds = mutableMapOf<String, Long>()
        materials.forEach { m ->
            materialIds[m.code] = db.rawMaterialDao().insert(m)
        }

        val suppliers = buildSuppliers()
        val supplier1Id = db.supplierDao().insert(suppliers[0])
        val supplier2Id = db.supplierDao().insert(suppliers[1])

        val products = buildProducts()
        val productIds = mutableMapOf<String, Long>()
        products.forEach { p ->
            productIds[p.code] = db.finishedProductDao().insert(p)
        }

        val now = System.currentTimeMillis()
        val todayMorning = Formatters.daysAgoMillis(0, 8, 30)
        val twoDaysAgo = Formatters.daysAgoMillis(2, 11, 0)

        db.purchaseDao().insertAll(
            listOf(
                PurchaseEntity(
                    supplierId = supplier1Id,
                    supplierName = suppliers[0].name,
                    materialId = materialIds["MP-004"] ?: 0L,
                    materialName = "Cobertura oscura 70%",
                    unit = "g",
                    quantity = 2500.0,
                    totalAmount = 4500.0,
                    unitCost = 1.80,
                    paymentChannel = PaymentChannel.TRANSFERENCIA,
                    dateMillis = todayMorning,
                    status = RecordStatus.ACTIVA,
                ),
                PurchaseEntity(
                    supplierId = supplier2Id,
                    supplierName = suppliers[1].name,
                    materialId = materialIds["MP-012"] ?: 0L,
                    materialName = "Azúcar refino",
                    unit = "kg",
                    quantity = 12.0,
                    totalAmount = 5040.0,
                    unitCost = 420.0,
                    paymentChannel = PaymentChannel.EFECTIVO,
                    dateMillis = twoDaysAgo,
                    status = RecordStatus.ACTIVA,
                ),
                PurchaseEntity(
                    supplierId = supplier1Id,
                    supplierName = suppliers[0].name,
                    materialId = materialIds["MP-001"] ?: 0L,
                    materialName = "Manteca de cacao refinada",
                    unit = "g",
                    quantity = 2000.0,
                    totalAmount = 2900.0,
                    unitCost = 1.45,
                    paymentChannel = PaymentChannel.EFECTIVO,
                    dateMillis = Formatters.daysAgoMillis(4, 9, 45),
                    status = RecordStatus.ACTIVA,
                ),
            ),
        )

        // Seed recipes matching both Recetas and Producción HTML screens
        val rec1Id = db.recipeDao().upsertRecipeWithIngredients(
            RecipeEntity(
                code = "PT-001",
                name = "Bombón de Avellana Clásico",
                yieldUnits = 40,
                salePrice = 95.0,
                targetMarginPct = 35.0,
                packagingCostPerUnit = 4.0,
                laborCost = 220.0,
                overheadCost = 120.0,
            ),
            listOf(
                RecipeIngredientEntity(recipeId = 0, materialId = materialIds["MP-004"] ?: 0L, materialName = "Cobertura oscura 70%", unit = "g", quantity = 450.0, isOptional = false),
                RecipeIngredientEntity(recipeId = 0, materialId = materialIds["MP-001"] ?: 0L, materialName = "Manteca de cacao refinada", unit = "g", quantity = 90.0, isOptional = false),
                RecipeIngredientEntity(recipeId = 0, materialId = materialIds["MP-011"] ?: 0L, materialName = "Avellana tostada", unit = "g", quantity = 220.0, isOptional = false),
                RecipeIngredientEntity(recipeId = 0, materialId = materialIds["MP-008"] ?: 0L, materialName = "Nibs de cacao tostado", unit = "g", quantity = 35.0, isOptional = true),
                RecipeIngredientEntity(recipeId = 0, materialId = materialIds["MP-009"] ?: 0L, materialName = "Polvo de oro comestible", unit = "g", quantity = 2.0, isOptional = true),
            ),
        )

        val rec2Id = db.recipeDao().upsertRecipeWithIngredients(
            RecipeEntity(
                code = "PT-002",
                name = "Tableta 70% Origen Baracoa",
                yieldUnits = 25,
                salePrice = 180.0,
                targetMarginPct = 40.0,
                packagingCostPerUnit = 8.0,
                laborCost = 280.0,
                overheadCost = 160.0,
            ),
            listOf(
                RecipeIngredientEntity(recipeId = 0, materialId = materialIds["MP-004"] ?: 0L, materialName = "Cobertura oscura 70%", unit = "g", quantity = 750.0, isOptional = false),
                RecipeIngredientEntity(recipeId = 0, materialId = materialIds["MP-001"] ?: 0L, materialName = "Manteca de cacao refinada", unit = "g", quantity = 100.0, isOptional = false),
                RecipeIngredientEntity(recipeId = 0, materialId = materialIds["MP-008"] ?: 0L, materialName = "Nibs de cacao tostado", unit = "g", quantity = 50.0, isOptional = true),
            ),
        )

        val rec3Id = db.recipeDao().upsertRecipeWithIngredients(
            RecipeEntity(
                code = "PT-003",
                name = "Trufa de Ron Añejo",
                yieldUnits = 60,
                salePrice = 65.0,
                targetMarginPct = 30.0,
                packagingCostPerUnit = 3.0,
                laborCost = 240.0,
                overheadCost = 110.0,
            ),
            listOf(
                RecipeIngredientEntity(recipeId = 0, materialId = materialIds["MP-004"] ?: 0L, materialName = "Cobertura oscura 70%", unit = "g", quantity = 500.0, isOptional = false),
                RecipeIngredientEntity(recipeId = 0, materialId = materialIds["MP-005"] ?: 0L, materialName = "Crema de leche fresca", unit = "ml", quantity = 350.0, isOptional = false),
                RecipeIngredientEntity(recipeId = 0, materialId = materialIds["MP-007"] ?: 0L, materialName = "Ron añejo Santiago", unit = "ml", quantity = 100.0, isOptional = false),
            ),
        )

        // Seed production batches
        db.productionBatchDao().insertAll(
            listOf(
                ProductionBatchEntity(
                    batchNumber = 12,
                    recipeId = rec1Id,
                    productCode = "PT-001",
                    productName = "Bombón de Avellana Clásico",
                    batchCount = 1,
                    actualYield = 40,
                    totalCost = 1808.50,
                    unitCost = 45.21,
                    laborCost = 220.0,
                    overheadCost = 120.0,
                    optionalCost = 0.0,
                    responsible = "Elena Morales",
                    notes = "Templado a 31°C, acabado brillante",
                    producedAtMillis = Formatters.daysAgoMillis(0, 10, 15),
                    status = RecordStatus.ACTIVA,
                ),
                ProductionBatchEntity(
                    batchNumber = 11,
                    recipeId = rec2Id,
                    productCode = "PT-002",
                    productName = "Tableta 70% Origen Baracoa",
                    batchCount = 1,
                    actualYield = 25,
                    totalCost = 2125.00,
                    unitCost = 85.00,
                    laborCost = 280.0,
                    overheadCost = 160.0,
                    optionalCost = 0.0,
                    responsible = "Carlos Ruiz",
                    notes = "Lote reserva fin de año",
                    producedAtMillis = Formatters.daysAgoMillis(0, 8, 40),
                    status = RecordStatus.ACTIVA,
                ),
                ProductionBatchEntity(
                    batchNumber = 10,
                    recipeId = rec3Id,
                    productCode = "PT-003",
                    productName = "Trufa de Ron Añejo",
                    batchCount = 1,
                    actualYield = 60,
                    totalCost = 1920.00,
                    unitCost = 32.00,
                    laborCost = 240.0,
                    overheadCost = 110.0,
                    optionalCost = 0.0,
                    responsible = "Elena Morales",
                    notes = "Ganache emulsionada con ron añejo",
                    producedAtMillis = Formatters.daysAgoMillis(1, 16, 20),
                    status = RecordStatus.CON_VENTAS,
                ),
                ProductionBatchEntity(
                    batchNumber = 9,
                    recipeId = rec1Id,
                    productCode = "PT-004",
                    productName = "Bombón de Naranja Confitada",
                    batchCount = 1,
                    actualYield = 30,
                    totalCost = 1140.00,
                    unitCost = 38.00,
                    laborCost = 200.0,
                    overheadCost = 100.0,
                    optionalCost = 0.0,
                    responsible = "Marta Pérez",
                    notes = "Anulado por error de temperatura",
                    producedAtMillis = Formatters.daysAgoMillis(2, 14, 10),
                    status = RecordStatus.ANULADA,
                ),
            ),
        )

        // Seed consumptions
        db.consumptionDao().insertAll(
            listOf(
                ConsumptionEntity(
                    itemType = ConsumptionItemType.MATERIAL,
                    itemId = materialIds["MP-004"] ?: 0L,
                    itemName = "Cobertura oscura 70%",
                    unit = "g",
                    quantity = 120.0,
                    unitCost = 1.80,
                    totalCost = 216.00,
                    reason = ConsumptionReason.MERMA,
                    notes = "Prueba de templado en nuevo molde",
                    createdAtMillis = Formatters.daysAgoMillis(0, 9, 30),
                    status = RecordStatus.ACTIVA,
                ),
                ConsumptionEntity(
                    itemType = ConsumptionItemType.PRODUCT,
                    itemId = productIds["PT-003"] ?: 0L,
                    itemName = "Trufa de Ron Añejo",
                    unit = "u",
                    quantity = 4.0,
                    unitCost = 32.00,
                    totalCost = 128.00,
                    reason = ConsumptionReason.CONSUMO_PERSONAL,
                    notes = "Degustación de equipo",
                    createdAtMillis = Formatters.daysAgoMillis(1, 18, 10),
                    status = RecordStatus.ACTIVA,
                ),
                ConsumptionEntity(
                    itemType = ConsumptionItemType.MATERIAL,
                    itemId = materialIds["MP-001"] ?: 0L,
                    itemName = "Manteca de cacao refinada",
                    unit = "g",
                    quantity = 80.0,
                    unitCost = 1.45,
                    totalCost = 116.00,
                    reason = ConsumptionReason.MERMA,
                    notes = "Derrame en mesada",
                    createdAtMillis = Formatters.daysAgoMillis(2, 15, 45),
                    status = RecordStatus.ACTIVA,
                ),
                ConsumptionEntity(
                    itemType = ConsumptionItemType.PRODUCT,
                    itemId = productIds["PT-001"] ?: 0L,
                    itemName = "Bombón de Avellana Clásico",
                    unit = "u",
                    quantity = 2.0,
                    unitCost = 45.21,
                    totalCost = 90.42,
                    reason = ConsumptionReason.CONSUMO_PERSONAL,
                    notes = "Registrado por error",
                    cancelReason = "Duplicado en turno mañana",
                    createdAtMillis = Formatters.daysAgoMillis(3, 11, 20),
                    status = RecordStatus.ANULADA,
                ),
            ),
        )

        // Seed sales
        val sale18Id = db.saleDao().insertSale(
            SaleEntity(
                ticketNumber = 18,
                primaryProductName = "Caja Degustación 12 Piezas",
                totalUnits = 2,
                subtotal = 1840.0,
                discountTotal = 0.0,
                tip = 50.0,
                total = 1890.0,
                totalCost = 879.54,
                margin = 960.46,
                paymentChannel = PaymentChannel.TRANSFERENCIA,
                notes = "",
                createdAtMillis = Formatters.daysAgoMillis(0, 11, 5),
                status = RecordStatus.ACTIVA,
            ),
        )
        db.saleDao().insertLines(
            listOf(
                SaleLineEntity(saleId = sale18Id, productId = productIds["PT-005"] ?: 0L, productCode = "PT-005", productName = "Caja Degustación 12 Piezas", quantity = 2, unitPrice = 920.0, unitCost = 439.77, discount = 0.0, lineTotal = 1840.0),
            ),
        )

        val sale17Id = db.saleDao().insertSale(
            SaleEntity(
                ticketNumber = 17,
                primaryProductName = "Bombón de Avellana Clásico",
                totalUnits = 12,
                subtotal = 1140.0,
                discountTotal = 40.0,
                tip = 0.0,
                total = 1100.0,
                totalCost = 542.52,
                margin = 557.48,
                paymentChannel = PaymentChannel.EFECTIVO,
                notes = "Desc. cliente frecuente",
                createdAtMillis = Formatters.daysAgoMillis(0, 10, 22),
                status = RecordStatus.ACTIVA,
            ),
        )
        db.saleDao().insertLines(
            listOf(
                SaleLineEntity(saleId = sale17Id, productId = productIds["PT-001"] ?: 0L, productCode = "PT-001", productName = "Bombón de Avellana Clásico", quantity = 12, unitPrice = 95.0, unitCost = 45.21, discount = 40.0, lineTotal = 1100.0),
            ),
        )

        val sale16Id = db.saleDao().insertSale(
            SaleEntity(
                ticketNumber = 16,
                primaryProductName = "Trufa de Ron Añejo",
                totalUnits = 8,
                subtotal = 520.0,
                discountTotal = 0.0,
                tip = 0.0,
                total = 520.0,
                totalCost = 256.0,
                margin = 264.0,
                paymentChannel = PaymentChannel.EFECTIVO,
                notes = "",
                createdAtMillis = Formatters.daysAgoMillis(0, 9, 15),
                status = RecordStatus.ACTIVA,
            ),
        )
        db.saleDao().insertLines(
            listOf(
                SaleLineEntity(saleId = sale16Id, productId = productIds["PT-003"] ?: 0L, productCode = "PT-003", productName = "Trufa de Ron Añejo", quantity = 8, unitPrice = 65.0, unitCost = 32.0, discount = 0.0, lineTotal = 520.0),
            ),
        )

        val sale15Id = db.saleDao().insertSale(
            SaleEntity(
                ticketNumber = 15,
                primaryProductName = "Tableta 70% Origen Baracoa",
                totalUnits = 3,
                subtotal = 540.0,
                discountTotal = 0.0,
                tip = 0.0,
                total = 540.0,
                totalCost = 255.0,
                margin = 285.0,
                paymentChannel = PaymentChannel.EFECTIVO,
                notes = "Devolución cliente",
                createdAtMillis = Formatters.daysAgoMillis(1, 17, 40),
                status = RecordStatus.ANULADA,
            ),
        )
        db.saleDao().insertLines(
            listOf(
                SaleLineEntity(saleId = sale15Id, productId = productIds["PT-002"] ?: 0L, productCode = "PT-002", productName = "Tableta 70% Origen Baracoa", quantity = 3, unitPrice = 180.0, unitCost = 85.0, discount = 0.0, lineTotal = 540.0),
            ),
        )

        // Seed audit trail & initial settings
        db.auditLogDao().insertAll(
            listOf(
                AuditLogEntity(
                    createdAtMillis = Formatters.daysAgoMillis(0, 11, 5),
                    module = "Ventas",
                    action = "Registro",
                    detail = "Ticket #18 · 2× Caja Degustación 12 Piezas (CUP 1,890.00)",
                ),
                AuditLogEntity(
                    createdAtMillis = Formatters.daysAgoMillis(0, 10, 15),
                    module = "Producción",
                    action = "Lote creado",
                    detail = "Lote #12 · Bombón de Avellana Clásico (40 u) por Elena Morales",
                ),
                AuditLogEntity(
                    createdAtMillis = Formatters.daysAgoMillis(0, 8, 30),
                    module = "Compras",
                    action = "Entrada",
                    detail = "Cobertura oscura 70% · 2,500 g (CUP 4,500.00) · Cacao del Oriente",
                ),
                AuditLogEntity(
                    createdAtMillis = now - 60_000L,
                    module = "Respaldo",
                    action = "Automático",
                    detail = "Base de datos local inicializada con datos del obrador",
                ),
            ),
        )

        db.settingsDao().save(AppSettingsEntity(id = 1, decimals = 2, allowDiscounts = true, currency = "CUP"))
    }
}
