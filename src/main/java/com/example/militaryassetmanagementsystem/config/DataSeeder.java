package com.example.militaryassetmanagementsystem.config;

import com.example.militaryassetmanagementsystem.domain.*;
import com.example.militaryassetmanagementsystem.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/**
 * Runs once on an empty database. Always creates the bootstrap admin; when {@code app.seed-demo-data=true}
 * it also creates three bases, a catalogue of equipment, one commander and one logistics officer per base,
 * and ~4 months of realistic, stock-consistent movement history so the dashboard has something to show.
 */
@Component
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final AppProperties props;
    private final PasswordEncoder encoder;
    private final AppUserRepository users;
    private final BaseRepository bases;
    private final EquipmentTypeRepository equipment;
    private final PurchaseRepository purchases;
    private final TransferRepository transfers;
    private final AssignmentRepository assignments;
    private final ExpenditureRepository expenditures;

    public DataSeeder(AppProperties props, PasswordEncoder encoder, AppUserRepository users, BaseRepository bases,
                      EquipmentTypeRepository equipment, PurchaseRepository purchases, TransferRepository transfers,
                      AssignmentRepository assignments, ExpenditureRepository expenditures) {
        this.props = props;
        this.encoder = encoder;
        this.users = users;
        this.bases = bases;
        this.equipment = equipment;
        this.purchases = purchases;
        this.transfers = transfers;
        this.assignments = assignments;
        this.expenditures = expenditures;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            return;
        }
        String adminPassword = props.bootstrapAdminPassword() == null || props.bootstrapAdminPassword().isBlank()
                ? "Admin@123" : props.bootstrapAdminPassword();
        AppUser admin = users.save(new AppUser("admin", encoder.encode(adminPassword), "System Administrator",
                Role.ADMIN, null));
        log.info("Bootstrap admin user 'admin' created");

        if (props.seedDemoData()) {
            seedDemo(admin);
        }
    }

    private void seedDemo(AppUser admin) {
        List<Base> baseList = List.of(
                bases.save(new Base("ALPHA", "Fort Alpha", "Northern Sector")),
                bases.save(new Base("BRAVO", "Camp Bravo", "Western Sector")),
                bases.save(new Base("CHARLIE", "Station Charlie", "Eastern Sector")));

        List<EquipmentType> eqList = List.of(
                equipment.save(new EquipmentType("Assault Rifle 5.56mm", EquipmentCategory.WEAPON, "pcs", "Standard issue rifle")),
                equipment.save(new EquipmentType("Pistol 9mm", EquipmentCategory.WEAPON, "pcs", "Sidearm")),
                equipment.save(new EquipmentType("Light Machine Gun", EquipmentCategory.WEAPON, "pcs", "Section support weapon")),
                equipment.save(new EquipmentType("Light Utility Vehicle", EquipmentCategory.VEHICLE, "vehicles", "4x4 utility vehicle")),
                equipment.save(new EquipmentType("Armoured Personnel Carrier", EquipmentCategory.VEHICLE, "vehicles", "Tracked APC")),
                equipment.save(new EquipmentType("Supply Truck", EquipmentCategory.VEHICLE, "vehicles", "6-ton cargo truck")),
                equipment.save(new EquipmentType("5.56mm Rounds", EquipmentCategory.AMMUNITION, "rounds", "Rifle ammunition")),
                equipment.save(new EquipmentType("9mm Rounds", EquipmentCategory.AMMUNITION, "rounds", "Pistol ammunition")),
                equipment.save(new EquipmentType("Fragmentation Grenade", EquipmentCategory.AMMUNITION, "pcs", "Hand grenade")),
                equipment.save(new EquipmentType("Night Vision Goggles", EquipmentCategory.EQUIPMENT, "pcs", "Gen-3 NVG")),
                equipment.save(new EquipmentType("Field Radio", EquipmentCategory.EQUIPMENT, "pcs", "VHF manpack radio")));

        String[][] staff = {
                {"commander.alpha", "Col. R. Mehta", "BASE_COMMANDER"}, {"logistics.alpha", "Maj. S. Iyer", "LOGISTICS_OFFICER"},
                {"commander.bravo", "Col. A. Fernandes", "BASE_COMMANDER"}, {"logistics.bravo", "Capt. N. Gill", "LOGISTICS_OFFICER"},
                {"commander.charlie", "Col. V. Rao", "BASE_COMMANDER"}, {"logistics.charlie", "Capt. P. Bose", "LOGISTICS_OFFICER"}};
        for (int i = 0; i < staff.length; i++) {
            Role role = Role.valueOf(staff[i][2]);
            String pwd = role == Role.BASE_COMMANDER ? "Commander@123" : "Logistics@123";
            users.save(new AppUser(staff[i][0], encoder.encode(pwd), staff[i][1], role, baseList.get(i / 2)));
        }

        seedMovements(admin, baseList, eqList);
        log.info("Demo data seeded: {} bases, {} equipment types, {} users", baseList.size(), eqList.size(), users.count());
    }

    /** Generates history while tracking stock in memory so no base ever goes negative. */
    private void seedMovements(AppUser admin, List<Base> baseList, List<EquipmentType> eqList) {
        Random rnd = new Random(42);
        LocalDate today = LocalDate.now();
        Map<String, Long> stock = new HashMap<>();
        String[] people = {"Sgt. K. Nair", "Cpl. J. Singh", "Lt. A. Khan", "Pvt. M. Das", "Capt. S. Rao",
                "Sgt. D. Thomas", "Cpl. H. Patel", "Lt. G. Menon", "Pvt. T. Roy", "Sgt. B. Kaur"};
        String[] units = {"1st Infantry Coy", "2nd Recce Platoon", "Signals Detachment", "Support Company"};
        String[] suppliers = {"Ordnance Factory Board", "Defence Vehicle Depot", "Central Ammunition Depot",
                "Electronics Supply Corp"};

        // 1. Initial stocking ~4 months ago
        LocalDate initial = today.minusDays(120);
        for (Base b : baseList) {
            double factor = 0.7 + rnd.nextDouble() * 0.6;
            for (EquipmentType e : eqList) {
                int qty = (int) Math.round(baseQty(e.getCategory()) * factor);
                purchases.save(new Purchase(b, e, qty, unitCost(e.getCategory()), supplier(e, suppliers),
                        "PO-INIT-" + b.getCode() + "-" + e.getId(), initial, "Initial stock allocation", admin));
                stock.merge(key(b, e), (long) qty, Long::sum);
            }
        }

        // 2. Daily activity (1-3 events a day) over the last ~100 days
        int seq = 1;
        for (LocalDate day = today.minusDays(100); !day.isAfter(today); day = day.plusDays(1)) {
            for (int n = 1 + rnd.nextInt(3); n > 0; n--) {
                Base b = baseList.get(rnd.nextInt(baseList.size()));
                EquipmentType e = eqList.get(rnd.nextInt(eqList.size()));
                int action = rnd.nextInt(10);
                long available = stock.getOrDefault(key(b, e), 0L);
    
                if (action <= 1) { // purchase
                    int qty = Math.max(1, (int) (baseQty(e.getCategory()) * (0.05 + rnd.nextDouble() * 0.15)));
                    purchases.save(new Purchase(b, e, qty, unitCost(e.getCategory()), supplier(e, suppliers),
                            "PO-%05d".formatted(seq++), day, "Replenishment order", admin));
                    stock.merge(key(b, e), (long) qty, Long::sum);
                } else if (action <= 4 && available > 4) { // transfer
                    Base to = baseList.get((baseList.indexOf(b) + 1 + rnd.nextInt(baseList.size() - 1)) % baseList.size());
                    int qty = (int) Math.max(1, available * (0.03 + rnd.nextDouble() * 0.07));
                    Transfer t = new Transfer(b, to, e, qty, day, "TR-%05d".formatted(seq++),
                            "Operational redistribution", admin);
                    t.approve(admin, day);
                    t.markReceived(admin, day);
                    transfers.save(t);
                    stock.merge(key(b, e), (long) -qty, Long::sum);
                    stock.merge(key(to, e), (long) qty, Long::sum);
                } else if (action <= 7 && e.getCategory() != EquipmentCategory.AMMUNITION && available > 2) { // assignment
                    int qty = (int) Math.max(1, Math.min(available / 10, 1 + rnd.nextInt(e.getCategory() == EquipmentCategory.VEHICLE ? 2 : 12)));
                    Assignment a = new Assignment(b, e, qty, people[rnd.nextInt(people.length)],
                            "SVC-" + (10000 + rnd.nextInt(89999)), units[rnd.nextInt(units.length)], day,
                            "Issued for duty", admin);
                    if (rnd.nextInt(3) == 0 && day.plusDays(7).isBefore(today)) {
                        a.markReturned(day.plusDays(3 + rnd.nextInt(5)));
                    } else {
                        stock.merge(key(b, e), (long) -qty, Long::sum);
                    }
                    assignments.save(a);
                } else if (available > 10) { // expenditure
                    boolean ammo = e.getCategory() == EquipmentCategory.AMMUNITION;
                    int qty = (int) Math.max(1, available * (ammo ? 0.04 + rnd.nextDouble() * 0.08 : 0.01));
                    expenditures.save(new Expenditure(b, e, qty, day,
                            ammo ? "Live-fire training exercise" : "Damaged beyond repair - written off", null, admin));
                    stock.merge(key(b, e), (long) -qty, Long::sum);
                }
            }
        }
    }

    private static String key(Base b, EquipmentType e) {
        return b.getCode() + "/" + e.getId();
    }

    private static int baseQty(EquipmentCategory c) {
        return switch (c) {
            case WEAPON -> 250;
            case VEHICLE -> 24;
            case AMMUNITION -> 20_000;
            case EQUIPMENT -> 120;
        };
    }

    private static BigDecimal unitCost(EquipmentCategory c) {
        return switch (c) {
            case WEAPON -> new BigDecimal("850.00");
            case VEHICLE -> new BigDecimal("65000.00");
            case AMMUNITION -> new BigDecimal("0.45");
            case EQUIPMENT -> new BigDecimal("3200.00");
        };
    }

    private static String supplier(EquipmentType e, String[] suppliers) {
        return suppliers[e.getCategory().ordinal() % suppliers.length];
    }
}
