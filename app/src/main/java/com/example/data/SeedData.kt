package com.example.data

object SeedData {
    val items = listOf(
        MasterItemEntity(
            id = "B0001", sku = "899276113", name = "Beras Pandan Wangi 5kg",
            alias = "Beras PW 5kg", unit = "SAK", itemType = "Barang",
            category = "Sembako", groupName = "Beras & Biji", rack = "R-A1",
            supplier = "PT Sumber Pangan Jaya", price = 78_000, cost = 65_000, stock = 45,
            isConsignment = false, isActive = true, promoQtyNote = "Beli ≥5 disc 3%"
        ),
        MasterItemEntity(
            id = "B0002", sku = "899276204", name = "Minyak Goreng 2L",
            alias = "Minyak 2L", unit = "PCH", itemType = "Barang",
            category = "Sembako", groupName = "Minyak & Bumbu", rack = "R-A2",
            supplier = "PT Sumber Pangan Jaya", price = 36_500, cost = 31_000, stock = 6,
            isConsignment = false, isActive = true
        ),
        MasterItemEntity(
            id = "B0003", sku = "899100210", name = "Kopi Susu Gula Aren 1L",
            alias = "Kopi Aren 1L", unit = "BTL", itemType = "Barang Gabungan",
            category = "Minuman", groupName = "Kopi & Susu", rack = "R-B1",
            supplier = "PT Kopi Nusantara", price = 42_000, cost = 28_000, stock = 28,
            isConsignment = false, isActive = true, promoQtyNote = "Beli 2 gratis gelas"
        ),
        MasterItemEntity(
            id = "B0004", sku = "899886620", name = "Gula Pasir Kristal 1kg",
            alias = "Gula 1kg", unit = "PCS", itemType = "Barang",
            category = "Sembako", groupName = "Minyak & Bumbu", rack = "R-A2",
            supplier = "CV Maju Distribusi", price = 17_500, cost = 14_500, stock = 0,
            isConsignment = false, isActive = true
        ),
        MasterItemEntity(
            id = "B0005", sku = "899600134", name = "Keripik Kentang Balado",
            alias = "Kripik Balado", unit = "PCS", itemType = "Barang",
            category = "Snack", groupName = "Keripik & Biskuit", rack = "R-C1",
            supplier = "UD Snack Makmur", price = 14_500, cost = 10_000, stock = 64,
            isConsignment = true, isActive = true
        ),
        MasterItemEntity(
            id = "B0006", sku = "899300881", name = "Teh Celup Melati Box",
            alias = "Teh Melati", unit = "BOX", itemType = "Barang",
            category = "Minuman", groupName = "Teh & Herbal", rack = "R-B2",
            supplier = "CV Maju Distribusi", price = 11_000, cost = 8_000, stock = 4,
            isConsignment = true, isActive = true
        ),
        MasterItemEntity(
            id = "B0007", sku = "899900412", name = "Jasa Kirim Dalam Kota",
            alias = "Ongkir Lokal", unit = "PAKET", itemType = "Jasa",
            category = "Operasional", groupName = "Layanan", rack = "-",
            supplier = "-", price = 15_000, cost = 5_000, stock = 999,
            isConsignment = false, isActive = true
        ),
        MasterItemEntity(
            id = "B0008", sku = "899770122", name = "Plastik Kresek Tebal 28",
            alias = "BHP Kresek", unit = "PAK", itemType = "BHP",
            category = "Operasional", groupName = "Kemasan", rack = "R-D1",
            supplier = "CV Maju Distribusi", price = 12_000, cost = 9_500, stock = 18,
            isConsignment = false, isActive = false
        )
    )

    val customers = listOf(
        CustomerEntity(
            id = "C0001", cardBarcode = "MBR-88001", name = "Warung Berkah",
            address = "Jl. Pandanaran No. 42", city = "Semarang", email = "berkah@mail.id",
            phone = "024-354-1122", whatsapp = "0812-3456-7890", tier = "Level 3",
            points = 1_240, creditLimit = 5_000_000, balance = 985_000,
            joinDate = "2025-06-15", expiryDate = "2027-06-15", birthDate = "1986-04-12",
            isActive = true, discountEnabled = true, pointsEnabled = true
        ),
        CustomerEntity(
            id = "C0002", cardBarcode = "MBR-88002", name = "Budi Santoso",
            address = "Jl. Gajah Mada No. 18", city = "Semarang", email = "budi.s@mail.id",
            phone = "0857-9911-2233", whatsapp = "0857-9911-2233", tier = "Level 1",
            points = 320, creditLimit = 1_500_000, balance = 0,
            joinDate = "2026-01-05", expiryDate = "2027-01-05", birthDate = "1992-08-21",
            isActive = true, discountEnabled = true, pointsEnabled = true
        ),
        CustomerEntity(
            id = "C0003", cardBarcode = "MBR-88003", name = "Toko Harapan Jaya",
            address = "Jl. Diponegoro No. 7", city = "Salatiga", email = "harapan@mail.id",
            phone = "0298-311-908", whatsapp = "0813-2244-6688", tier = "Level 4",
            points = 0, creditLimit = 10_000_000, balance = 858_000,
            joinDate = "2024-11-12", expiryDate = "2026-11-30", birthDate = "",
            isActive = true, discountEnabled = true, pointsEnabled = false
        ),
        CustomerEntity(
            id = "C0004", cardBarcode = "MBR-88004", name = "Siti Rahmawati",
            address = "Jl. Pemuda No. 90", city = "Kendal", email = "siti.r@mail.id",
            phone = "0821-7788-5544", whatsapp = "0821-7788-5544", tier = "Level 2",
            points = 85, creditLimit = 0, balance = 0,
            joinDate = "2025-09-01", expiryDate = "2026-09-01", birthDate = "1995-02-14",
            isActive = false, discountEnabled = false, pointsEnabled = false
        )
    )

    val suppliers = listOf(
        SupplierEntity(
            id = "S0001", name = "PT Sumber Pangan Jaya",
            address = "Kawasan Industri Candi Blok B2", city = "Semarang",
            contact = "024-7788-9900", whatsapp = "0811-2233-4455", email = "order@sumberpangan.co.id",
            terms = "Tempo 14 Hari", establishedDate = "2014-03-10",
            creditLimit = 50_000_000, debt = 6_450_000, isActive = true
        ),
        SupplierEntity(
            id = "S0002", name = "CV Maju Distribusi",
            address = "Jl. Kaligawe Raya Km. 5", city = "Semarang",
            contact = "024-5566-1122", whatsapp = "0812-9988-7766", email = "sales@majudist.id",
            terms = "Cash", establishedDate = "2018-07-22",
            creditLimit = 20_000_000, debt = 0, isActive = true
        ),
        SupplierEntity(
            id = "S0003", name = "PT Kopi Nusantara",
            address = "Jl. Slamet Riyadi No. 115", city = "Solo",
            contact = "0271-642-880", whatsapp = "0815-4433-2211", email = "cs@kopinusantara.id",
            terms = "Tempo 30 Hari", establishedDate = "2016-11-01",
            creditLimit = 35_000_000, debt = 2_800_000, isActive = true
        ),
        SupplierEntity(
            id = "S0004", name = "UD Snack Makmur",
            address = "Jl. Sudirman No. 28", city = "Kudus",
            contact = "0291-432-119", whatsapp = "0856-7711-2299", email = "udsnack@mail.id",
            terms = "Tempo 7 Hari", establishedDate = "2020-01-15",
            creditLimit = 0, debt = 1_200_000, isActive = false
        )
    )

    val employees = listOf(
        EmployeeEntity(
            id = "E0001", name = "Asif Dzaki", role = "Super Admin", shift = "Shift Pagi",
            address = "Jl. Ahmad Yani No. 12", city = "Semarang", phone = "0812-1000-2000",
            whatsapp = "0812-1000-2000", email = "asif@backoffice.local", birthDate = "1993-05-14",
            isActive = true, commissionEnabled = false, commissionBasis = "Per Faktur Jual", commissionPct = 0.0
        ),
        EmployeeEntity(
            id = "E0002", name = "Rina Marlina", role = "Kasir", shift = "Shift Sore",
            address = "Jl. Majapahit No. 55", city = "Semarang", phone = "0857-3344-5566",
            whatsapp = "0857-3344-5566", email = "rina@backoffice.local", birthDate = "1998-09-20",
            isActive = true, commissionEnabled = true, commissionBasis = "Per Faktur Jual", commissionPct = 1.5
        ),
        EmployeeEntity(
            id = "E0003", name = "Darmawan Putra", role = "Manager Toko", shift = "Full Time",
            address = "Jl. Sriwijaya No. 19", city = "Semarang", phone = "0813-7788-9900",
            whatsapp = "0813-7788-9900", email = "darmawan@backoffice.local", birthDate = "1990-12-03",
            isActive = true, commissionEnabled = true, commissionBasis = "Per Item Barang", commissionPct = 2.0
        ),
        EmployeeEntity(
            id = "E0004", name = "Larasati Putri", role = "Gudang", shift = "Shift Pagi",
            address = "Jl. Veteran No. 8", city = "Kendal", phone = "0822-6655-4433",
            whatsapp = "0822-6655-4433", email = "laras@backoffice.local", birthDate = "1999-03-27",
            isActive = false, commissionEnabled = false, commissionBasis = "Per Faktur Jual", commissionPct = 0.0
        )
    )

    val sales = listOf(
        SaleEntity(
            id = "TRX-20261220-01",
            customer = "Budi Santoso",
            cashier = "Rina Marlina",
            method = "QRIS",
            status = "Lunas",
            dateIso = "2026-12-20",
            notes = "09:15 • Pembelian eceran kasir 1",
            total = 229_000,
            paidAmount = 229_000,
            discount = 10_000,
            tax = 22_900,
            itemsSummary = "2x Beras Pandan Wangi 5kg||2x Minyak Goreng 2L"
        ),
        SaleEntity(
            id = "TRX-20261220-02",
            customer = "Warung Berkah",
            cashier = "Rina Marlina",
            method = "Debit BCA",
            status = "Lunas",
            dateIso = "2026-12-20",
            notes = "11:40 • Restock mingguan warung",
            total = 518_000,
            paidAmount = 518_000,
            discount = 20_000,
            tax = 51_800,
            itemsSummary = "5x Beras Pandan Wangi 5kg||4x Minyak Goreng 2L"
        ),
        SaleEntity(
            id = "TRX-20261220-03",
            customer = "Siti Rahmawati",
            cashier = "Darmawan Putra",
            method = "Tunai",
            status = "Lunas",
            dateIso = "2026-12-20",
            notes = "15:20 • Belanja minuman & snack",
            total = 155_000,
            paidAmount = 155_000,
            discount = 0,
            tax = 15_500,
            itemsSummary = "3x Kopi Susu Gula Aren 1L||2x Keripik Kentang Balado"
        ),
        SaleEntity(
            id = "TRX-20261219-04",
            customer = "Toko Harapan Jaya",
            cashier = "Rina Marlina",
            method = "Transfer BCA",
            status = "Lunas",
            dateIso = "2026-12-19",
            notes = "10:10 • Order grosir pengiriman pagi",
            total = 1_195_000,
            paidAmount = 1_195_000,
            discount = 45_000,
            tax = 119_500,
            itemsSummary = "10x Beras Pandan Wangi 5kg||8x Minyak Goreng 2L||10x Teh Celup Melati Box"
        ),
        SaleEntity(
            id = "TRX-20261219-05",
            customer = "Budi Santoso",
            cashier = "Darmawan Putra",
            method = "Kredit Mandiri",
            status = "Lunas",
            dateIso = "2026-12-19",
            notes = "16:45 • Transaksi sore kartu kredit",
            total = 266_000,
            paidAmount = 266_000,
            discount = 0,
            tax = 26_600,
            itemsSummary = "4x Kopi Susu Gula Aren 1L||6x Keripik Kentang Balado||1x Jasa Kirim Dalam Kota"
        ),
        SaleEntity(
            id = "TRX-20261218-06",
            customer = "Warung Berkah",
            cashier = "Rina Marlina",
            method = "Kredit Tempo",
            status = "Belum Lunas",
            dateIso = "2026-12-18",
            dueDateIso = "2027-01-02",
            notes = "13:05 • Kredit tempo 14 hari (DP Rp 500.000)",
            total = 1_485_000,
            paidAmount = 500_000,
            discount = 50_000,
            tax = 148_500,
            itemsSummary = "15x Beras Pandan Wangi 5kg||10x Minyak Goreng 2L"
        ),
        SaleEntity(
            id = "TRX-20261217-07",
            customer = "Siti Rahmawati",
            cashier = "Asif Dzaki",
            method = "QRIS",
            status = "Lunas",
            dateIso = "2026-12-17",
            notes = "14:30 • Pembelian reguler",
            total = 249_500,
            paidAmount = 249_500,
            discount = 5_000,
            tax = 24_950,
            itemsSummary = "3x Minyak Goreng 2L||2x Kopi Susu Gula Aren 1L||4x Teh Celup Melati Box"
        ),
        SaleEntity(
            id = "TRX-20261216-08",
            customer = "Toko Harapan Jaya",
            cashier = "Rina Marlina",
            method = "Kredit Tempo",
            status = "Belum Lunas",
            dateIso = "2026-12-16",
            dueDateIso = "2026-12-19",
            notes = "09:50 • Pembelian stok awal pekan (Jatuh tempo)",
            total = 858_000,
            paidAmount = 300_000,
            discount = 20_000,
            tax = 85_800,
            itemsSummary = "8x Beras Pandan Wangi 5kg||6x Kopi Susu Gula Aren 1L"
        ),
        SaleEntity(
            id = "TRX-20261215-09",
            customer = "Siti Rahmawati",
            cashier = "Darmawan Putra",
            method = "Tunai",
            status = "Lunas",
            dateIso = "2026-12-15",
            notes = "18:10 • Transaksi langsung lunas",
            total = 171_000,
            paidAmount = 171_000,
            discount = 0,
            tax = 17_100,
            itemsSummary = "2x Kopi Susu Gula Aren 1L||6x Keripik Kentang Balado"
        ),
        SaleEntity(
            id = "TRX-20261212-10",
            customer = "Warung Berkah",
            cashier = "Rina Marlina",
            method = "Debit BCA",
            status = "Lunas",
            dateIso = "2026-12-12",
            notes = "11:25 • Repeat order sembako",
            total = 749_000,
            paidAmount = 749_000,
            discount = 15_000,
            tax = 74_900,
            itemsSummary = "6x Beras Pandan Wangi 5kg||6x Minyak Goreng 2L||5x Teh Celup Melati Box"
        ),
        SaleEntity(
            id = "TRX-20261208-11",
            customer = "Budi Santoso",
            cashier = "Asif Dzaki",
            method = "QRIS",
            status = "Lunas",
            dateIso = "2026-12-08",
            notes = "19:35 • Belanja malam kasir 2",
            total = 327_500,
            paidAmount = 327_500,
            discount = 0,
            tax = 32_750,
            itemsSummary = "5x Kopi Susu Gula Aren 1L||5x Keripik Kentang Balado||4x Teh Celup Melati Box"
        ),
        SaleEntity(
            id = "TRX-20261202-12",
            customer = "Toko Harapan Jaya",
            cashier = "Rina Marlina",
            method = "Debit BCA",
            status = "Batal",
            dateIso = "2026-12-02",
            notes = "12:15 • Dibatalkan karena revisi qty pesanan",
            total = 58_000,
            paidAmount = 0,
            discount = 0,
            tax = 5_800,
            itemsSummary = "4x Keripik Kentang Balado"
        ),
        SaleEntity(
            id = "TRX-20261125-13",
            customer = "Warung Berkah",
            cashier = "Darmawan Putra",
            method = "Tunai",
            status = "Lunas",
            dateIso = "2026-11-25",
            notes = "10:05 • Pembelian akhir bulan lalu",
            total = 656_000,
            paidAmount = 656_000,
            discount = 10_000,
            tax = 65_600,
            itemsSummary = "7x Beras Pandan Wangi 5kg||3x Minyak Goreng 2L"
        )
    )

    val purchaseOrders = listOf(
        PurchaseOrderEntity(
            poNumber = "PO-2026-094",
            supplier = "PT Sumber Pangan Jaya",
            warehouse = "Gudang Utama",
            eta = "Besok, 21 Des",
            dateIso = "2026-12-20",
            dueDateIso = "2027-01-03",
            paymentMethod = "Tempo 14 Hari",
            notes = "Restock beras & minyak gudang utama",
            total = 12_450_000,
            paidAmount = 0L,
            status = "Dikirim",
            itemsSummary = "120x Beras Pandan Wangi 5kg||150x Minyak Goreng 2L"
        ),
        PurchaseOrderEntity(
            poNumber = "PO-2026-093",
            supplier = "CV Maju Distribusi",
            warehouse = "Gudang Utama",
            eta = "23 Des 2026",
            dateIso = "2026-12-16",
            dueDateIso = "2026-12-16",
            paymentMethod = "Cash",
            notes = "Pengiriman pagi sebelum jam 10",
            total = 4_850_000,
            paidAmount = 0L,
            status = "Menunggu",
            itemsSummary = "200x Gula Pasir Kristal 1kg||240x Teh Celup Melati Box"
        ),
        PurchaseOrderEntity(
            poNumber = "PO-2026-092",
            supplier = "PT Kopi Nusantara",
            warehouse = "Gudang Minuman",
            eta = "Diterima 15 Des",
            dateIso = "2026-12-14",
            dueDateIso = "2027-01-13",
            paymentMethod = "Tempo 30 Hari",
            notes = "Termasuk promo display botol",
            total = 4_800_000,
            paidAmount = 2_000_000L,
            status = "Diterima",
            itemsSummary = "170x Kopi Susu Gula Aren 1L"
        ),
        PurchaseOrderEntity(
            poNumber = "PO-2026-091",
            supplier = "UD Snack Makmur",
            warehouse = "Gudang Utama",
            eta = "Diterima 06 Des",
            dateIso = "2026-12-04",
            dueDateIso = "2026-12-11",
            paymentMethod = "Tempo 7 Hari",
            notes = "Konsinyasi batch Desember (jatuh tempo)",
            total = 3_000_000,
            paidAmount = 1_800_000L,
            status = "Diterima",
            itemsSummary = "300x Keripik Kentang Balado"
        ),
        PurchaseOrderEntity(
            poNumber = "PO-2026-090",
            supplier = "PT Sumber Pangan Jaya",
            warehouse = "Gudang Utama",
            eta = "Diterima 02 Des",
            dateIso = "2026-12-01",
            dueDateIso = "2026-12-15",
            paymentMethod = "Tempo 14 Hari",
            notes = "Batch awal Desember",
            total = 9_450_000,
            paidAmount = 3_000_000L,
            status = "Diterima",
            itemsSummary = "100x Beras Pandan Wangi 5kg||95x Minyak Goreng 2L"
        )
    )

    val transactionReturns = listOf(
        TransactionReturnEntity(
            id = "RJ-20261219-01",
            returnType = "SALE",
            refNumber = "TRX-20261219-04",
            partyName = "Toko Harapan Jaya",
            dateIso = "2026-12-19",
            reason = "Kemasan penyok 2 dus teh celup saat bongkar",
            itemsSummary = "2x Teh Celup Melati Box",
            total = 22_000L,
            status = "Selesai"
        ),
        TransactionReturnEntity(
            id = "RJ-20261215-02",
            returnType = "SALE",
            refNumber = "TRX-20261215-09",
            partyName = "Siti Rahmawati",
            dateIso = "2026-12-16",
            reason = "Pelanggan tukar varian snack",
            itemsSummary = "1x Keripik Kentang Balado",
            total = 14_500L,
            status = "Selesai"
        ),
        TransactionReturnEntity(
            id = "RB-20261215-01",
            returnType = "PURCHASE",
            refNumber = "PO-2026-092",
            partyName = "PT Kopi Nusantara",
            dateIso = "2026-12-15",
            reason = "Segel tutup 5 botol bocor saat pengiriman",
            itemsSummary = "5x Kopi Susu Gula Aren 1L",
            total = 140_000L,
            status = "Diterima Pemasok"
        )
    )

    val installments = listOf(
        InstallmentPaymentEntity(
            id = "PIU-20261218-01",
            txType = "RECEIVABLE",
            refNumber = "TRX-20261218-06",
            partyName = "Warung Berkah",
            dateIso = "2026-12-18",
            amount = 500_000L,
            method = "Transfer BCA",
            notes = "Uang muka (DP) faktur tempo"
        ),
        InstallmentPaymentEntity(
            id = "PIU-20261217-02",
            txType = "RECEIVABLE",
            refNumber = "TRX-20261216-08",
            partyName = "Toko Harapan Jaya",
            dateIso = "2026-12-17",
            amount = 300_000L,
            method = "Tunai",
            notes = "Cicilan tahap 1"
        ),
        InstallmentPaymentEntity(
            id = "HUT-20261215-01",
            txType = "PAYABLE",
            refNumber = "PO-2026-092",
            partyName = "PT Kopi Nusantara",
            dateIso = "2026-12-15",
            amount = 2_000_000L,
            method = "Transfer BCA",
            notes = "Pembayaran termin pertama"
        ),
        InstallmentPaymentEntity(
            id = "HUT-20261209-02",
            txType = "PAYABLE",
            refNumber = "PO-2026-091",
            partyName = "UD Snack Makmur",
            dateIso = "2026-12-09",
            amount = 1_800_000L,
            method = "Transfer Mandiri",
            notes = "Angsuran konsinyasi minggu 2"
        ),
        InstallmentPaymentEntity(
            id = "HUT-20261210-03",
            txType = "PAYABLE",
            refNumber = "PO-2026-090",
            partyName = "PT Sumber Pangan Jaya",
            dateIso = "2026-12-10",
            amount = 3_000_000L,
            method = "Transfer BCA",
            notes = "Cicilan 1 faktur PO-090"
        )
    )

    val bilyetGiros = listOf(
        BilyetGiroEntity(
            giroNumber = "BG-BCA-2026-881",
            bankName = "Bank BCA",
            supplier = "PT Sumber Pangan Jaya",
            refPoNumber = "PO-2026-090",
            issueDateIso = "2026-12-12",
            dueDateIso = "2026-12-28",
            amount = 3_450_000L,
            status = "Menunggu Cair",
            notes = "Kliring akhir bulan Desember"
        ),
        BilyetGiroEntity(
            giroNumber = "BG-MDR-2026-412",
            bankName = "Bank Mandiri",
            supplier = "PT Kopi Nusantara",
            refPoNumber = "PO-2026-092",
            issueDateIso = "2026-12-15",
            dueDateIso = "2027-01-10",
            amount = 2_800_000L,
            status = "Menunggu Cair",
            notes = "Pelunasan sisa faktur PO-092"
        ),
        BilyetGiroEntity(
            giroNumber = "BG-BRI-2026-205",
            bankName = "Bank BRI",
            supplier = "UD Snack Makmur",
            refPoNumber = "PO-2026-091",
            issueDateIso = "2026-12-05",
            dueDateIso = "2026-12-12",
            amount = 1_800_000L,
            status = "Cair",
            notes = "Sudah cair rekening giro utama"
        )
    )
}
