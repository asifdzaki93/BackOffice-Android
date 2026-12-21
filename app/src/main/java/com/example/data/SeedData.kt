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
            points = 1_240, creditLimit = 5_000_000, balance = 1_480_000,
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
            points = 0, creditLimit = 10_000_000, balance = 2_350_000,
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
            creditLimit = 50_000_000, debt = 12_450_000, isActive = true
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
            creditLimit = 35_000_000, debt = 4_800_000, isActive = true
        ),
        SupplierEntity(
            id = "S0004", name = "UD Snack Makmur",
            address = "Jl. Sudirman No. 28", city = "Kudus",
            contact = "0291-432-119", whatsapp = "0856-7711-2299", email = "udsnack@mail.id",
            terms = "Tempo 7 Hari", establishedDate = "2020-01-15",
            creditLimit = 0, debt = 0, isActive = false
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
            method = "QRIS",
            status = "Lunas",
            dateIso = "2026-12-20",
            notes = "Pembelian eceran kasir 1",
            total = 245_000,
            discount = 10_000,
            tax = 24_500,
            itemsSummary = "2x Beras Pandan Wangi 5kg||2x Minyak Goreng 2L"
        ),
        SaleEntity(
            id = "TRX-20261220-02",
            customer = "Warung Berkah",
            method = "Transfer",
            status = "Pending",
            dateIso = "2026-12-18",
            notes = "Menunggu konfirmasi bukti transfer BCA",
            total = 1_480_000,
            discount = 50_000,
            tax = 148_000,
            itemsSummary = "15x Beras Pandan Wangi 5kg||10x Minyak Goreng 2L"
        ),
        SaleEntity(
            id = "TRX-20261215-03",
            customer = "Siti Rahmawati",
            method = "Tunai",
            status = "Lunas",
            dateIso = "2026-12-15",
            notes = "Transaksi langsung lunas",
            total = 84_000,
            discount = 0,
            tax = 8_400,
            itemsSummary = "2x Kopi Susu Gula Aren 1L"
        ),
        SaleEntity(
            id = "TRX-20261202-09",
            customer = "Toko Harapan Jaya",
            method = "Debit",
            status = "Batal",
            dateIso = "2026-12-02",
            notes = "Dibatalkan karena revisi qty pesanan",
            total = 58_000,
            discount = 0,
            tax = 5_800,
            itemsSummary = "4x Keripik Kentang Balado"
        )
    )

    val purchaseOrders = listOf(
        PurchaseOrderEntity(
            poNumber = "PO-2026-094", supplier = "PT Sumber Pangan Jaya",
            eta = "Besok, 21 Des", dateIso = "2026-12-20", paymentMethod = "Tempo 14 Hari",
            notes = "Restock beras & minyak gudang utama", total = 12_450_000, status = "Dikirim"
        ),
        PurchaseOrderEntity(
            poNumber = "PO-2026-093", supplier = "CV Maju Distribusi",
            eta = "23 Des 2026", dateIso = "2026-12-16", paymentMethod = "Cash",
            notes = "Pengiriman pagi sebelum jam 10", total = 8_200_000, status = "Menunggu"
        ),
        PurchaseOrderEntity(
            poNumber = "PO-2026-092", supplier = "PT Kopi Nusantara",
            eta = "Hari ini", dateIso = "2026-12-14", paymentMethod = "Tempo 30 Hari",
            notes = "Termasuk promo display botol", total = 4_800_000, status = "Dikirim"
        ),
        PurchaseOrderEntity(
            poNumber = "PO-2026-091", supplier = "UD Snack Makmur",
            eta = "19 Des 2026", dateIso = "2026-12-04", paymentMethod = "Tempo 7 Hari",
            notes = "Konsinyasi batch Desember", total = 3_000_000, status = "Diterima"
        )
    )
}
