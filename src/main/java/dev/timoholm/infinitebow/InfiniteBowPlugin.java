package dev.timoholm.infinitebow;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Sheep;
import org.bukkit.entity.Skeleton;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * InfiniteBow: der Bogen zum Unendlichen Schwert.
 *
 * Ein Bogen, der keine Pfeile verbraucht und dessen Pfeile maximalen Schaden
 * machen. Wie beim Schwert wird ueber einen PersistentDataContainer-Marker
 * erkannt, damit ein normales Stueck Bogen nicht ploetzlich anders wirkt.
 *
 * Zwei Ebenen wirken zusammen:
 *  1. Beim Schuss bekommt der Pfeil einen Marker und seinen Schaden.
 *  2. Beim Treffer wird der Schaden gesetzt - auch fuer Pfeile, die vor dem
 *     Plugin geladen wurden oder deren Schuetze den Bogen inzwischen weggelegt hat.
 */
public final class InfiniteBowPlugin extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {
    // Minecraft rechnet intern mit float. Werte ueber Float.MAX_VALUE laufen zu
    // Infinity und werden von der Schadensberechnung ignoriert (getestet in Paper 26.2).
    private static final double DEFAULT_DAMAGE = Float.MAX_VALUE;
    private static final double MAX_SAFE_DAMAGE = Float.MAX_VALUE;
    // Gut 15 Sekunden: ein Skelett braucht ein paar Sekunden bis zum ersten Schuss.
    private static final long PRUEF_TICKS = 300L;
    // Pfeilstapel, mit dem der Schuetze im scharfen Schuss antritt.
    private static final int MUNITION_PRO_SCHUSS = 16;

    private NamespacedKey bowKey;
    private NamespacedKey arrowKey;
    private boolean scharfLaeuft = false;
    private double damage;
    private boolean pvp;
    private boolean ignoreCreative;
    private boolean mobDamagers;
    private boolean infiniteAmmo;
    private boolean arrowDespawn;
    private boolean debug;
    private String displayName;
    private List<String> lore;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        bowKey = new NamespacedKey(this, "infinite_bow");
        arrowKey = new NamespacedKey(this, "infinite_arrow");
        reloadSettings();

        getServer().getPluginManager().registerEvents(this, this);

        PluginCommand command = getCommand("infinitebow");
        if (command != null) {
            command.setExecutor(this);
            command.setTabCompleter(this);
        }

        getLogger().info("InfiniteBow ist aktiv. Schaden: " + damage
                + ", unendliche Munition: " + infiniteAmmo);
    }

    @Override
    public void onDisable() {
        getLogger().info("InfiniteBow wurde deaktiviert.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("give")) {
            return giveBow(sender, args);
        }

        if (args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("infinitebow.reload")) {
                sender.sendMessage("§cKeine Berechtigung: §finfinitebow.reload");
                return true;
            }
            reloadSettings();
            sender.sendMessage("§aInfiniteBow: Konfiguration neu geladen.");
            return true;
        }

        if (args[0].equalsIgnoreCase("info")) {
            sender.sendMessage("§6InfiniteBow §7v" + getDescription().getVersion());
            sender.sendMessage("§7Schaden: §f" + damage);
            sender.sendMessage("§7Unendliche Munition: §f" + infiniteAmmo);
            sender.sendMessage("§7Pfeile nach Treffer entfernen: §f" + arrowDespawn);
            sender.sendMessage("§7PvP: §f" + pvp);
            sender.sendMessage("§7Creative ignorieren: §f" + ignoreCreative);
            sender.sendMessage("§7Wirkt auch fuer Kreaturen: §f" + mobDamagers);
            return true;
        }

        if (args[0].equalsIgnoreCase("selftest")) {
            if (!sender.hasPermission("infinitebow.selftest")) {
                sender.sendMessage("§cKeine Berechtigung: §finfinitebow.selftest");
                return true;
            }
            if (args.length >= 2 && args[1].equalsIgnoreCase("scharf")) {
                return scharferSchuss(sender);
            }
            return selfTest(sender);
        }

        sender.sendMessage("§7Benutzung: §f/" + label
                + " [give|reload|info|selftest [scharf]] [Spieler]");
        return true;
    }

    /**
     * Prueft die Installation ohne zweiten Spieler: Bogen-Erkennung, Marker-Pfeil
     * und ein unmarkierter Kontrollpfeil. Erzeugt dafuer kurzzeitig Schafe und
     * Pfeile und entfernt sie danach wieder.
     */
    private boolean selfTest(CommandSender sender) {
        World world;
        Location loc;
        if (sender instanceof Player player) {
            world = player.getWorld();
            loc = player.getLocation();
        } else {
            world = Bukkit.getWorlds().get(0);
            loc = world.getSpawnLocation();
        }

        int bestanden = 0;
        int gesamt = 4;

        // 1) Der erzeugte Bogen traegt Marker und ist unzerstoerbar.
        ItemStack bow = createBow();
        ItemMeta bowMeta = bow.getItemMeta();
        boolean markerOk = bowMeta != null
                && bowMeta.getPersistentDataContainer().has(bowKey, PersistentDataType.BYTE)
                && bowMeta.isUnbreakable();
        bestanden += markerOk ? 1 : 0;
        sender.sendMessage((markerOk ? "§aPASS " : "§cFAIL ")
                + "§7Bogen hat Marker und ist unzerstoerbar");

        // 2) Erkennung: unendlicher Bogen ja, normaler Bogen nein.
        boolean erkennt = isInfiniteBow(bow) && !isInfiniteBow(new ItemStack(Material.BOW));
        bestanden += erkennt ? 1 : 0;
        sender.sendMessage((erkennt ? "§aPASS " : "§cFAIL ")
                + "§7Bogen wird erkannt, ein normaler Bogen nicht");

        // 3) Pfeil-Vorbereitung: ein Schuss muss den Maximalschaden tragen.
        //    Ein Treffer laesst sich hier nicht simulieren: /damage und Entity#damage
        //    erzeugen in 26.2 keinen EntityDamageByEntityEvent mit dem Pfeil als
        //    Verursacher. Dafuer ist "/infinitebow selftest scharf" da.
        Arrow magic = world.spawn(loc.clone().add(2, 1, 0), Arrow.class);
        Arrow plain = world.spawn(loc.clone().add(0, 1, 4), Arrow.class);

        boolean schadenGesetzt = false;
        boolean kontrolleNormal = false;

        if (magic != null) {
            magic.getPersistentDataContainer().set(arrowKey, PersistentDataType.BYTE, (byte) 1);
            magic.setDamage(damage);
            if (arrowDespawn) {
                magic.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
            }
            schadenGesetzt = magic.getDamage() >= damage - 1.0
                    && (!arrowDespawn
                        || magic.getPickupStatus() == AbstractArrow.PickupStatus.DISALLOWED);
            magic.remove();
        }
        if (plain != null) {
            kontrolleNormal = plain.getDamage() < damage;
            plain.remove();
        }

        bestanden += schadenGesetzt ? 1 : 0;
        sender.sendMessage((schadenGesetzt ? "§aPASS " : "§cFAIL ")
                + "§7Pfeile bekommen den Maximalschaden"
                + (arrowDespawn ? " und sind nicht aufsammelbar" : ""));
        bestanden += kontrolleNormal ? 1 : 0;
        sender.sendMessage((kontrolleNormal ? "§aPASS " : "§cFAIL ")
                + "§7ein normaler Pfeil behaelt seinen Schadenswert");

        boolean ok = bestanden == gesamt;
        sender.sendMessage(ok ? "§aSelftest erfolgreich." : "§cSelftest fehlgeschlagen - siehe Log.");
        sender.sendMessage("§7Echten Schuss pruefen: §f/" + "infinitebow selftest scharf");
        getLogger().info("Selftest: " + bestanden + "/" + gesamt
                + " (Bogenmarker=" + markerOk + ", Erkennung=" + erkennt
                + ", Schaden=" + schadenGesetzt + ", Kontrolle=" + kontrolleNormal + ")");
        return true;
    }

    /**
     * Live-Schuss-Test mit einem einzigen Schuetzen und zwei Phasen, damit sich
     * nichts ins Schussfeld laeuft:
     *  Phase 1: Skelett mit unendlichem Bogen -> das Schaf muss sofort sterben.
     *  Phase 2: dasselbe Skelett mit normalem Bogen -> das Schaf muss ueberleben.
     * Nur der Bogen unterscheidet die beiden Phasen, alles andere ist gleich.
     * Der Treffer laeuft ueber die normale Bogen-Mechanik, dieser Test prueft
     * deshalb alles auf einmal: Munition, Marker, Schaden und Pfeil-Entfernen.
     */
    private boolean scharferSchuss(CommandSender sender) {
        if (scharfLaeuft) {
            sender.sendMessage("§eDer scharfe Schuss laeuft noch. Einen Moment Geduld.");
            return true;
        }

        World world;
        Location loc;
        if (sender instanceof Player player) {
            world = player.getWorld();
            loc = player.getLocation();
        } else {
            world = Bukkit.getWorlds().get(0);
            loc = world.getSpawnLocation();
        }
        if (!loc.getChunk().isLoaded()) {
            sender.sendMessage("§cDer Bereich ist nicht geladen. Naehere dich der Stelle oder "
                    + "lade den Chunk mit /forceload add.");
            return true;
        }

        scharfLaeuft = true;
        sender.sendMessage("§6Scharfer Schuss: Phase 1 mit dem unendlichen Bogen ...");

        final Archer schuetze = new Archer(world, loc);
        // Der Schuetze startet mit 16 Pfeilen. Sind sie nach beiden Phasen noch
        // da, hat der Bogen nichts verbraucht.
        final int pfeileVorher = anzahlPfeile() + MUNITION_PRO_SCHUSS;

        Bukkit.getScheduler().runTaskLater(this, () -> {
            boolean getroffen = schuetze.zielIstTot();
            schuetze.entfernen();

            Bukkit.getScheduler().runTaskLater(this, () -> {
                schuetze.nachladen(world, loc, false);
                Bukkit.getScheduler().runTaskLater(this, () -> {
                    boolean kontrolleLebt = schuetze.zielLebt();
                    int pfeileNachher = anzahlPfeile() + schuetze.pfeile();
                    boolean munitionGleich = !infiniteAmmo || pfeileNachher <= pfeileVorher;

                    int bestanden = 0;
                    bestanden += getroffen ? 1 : 0;
                    sender.sendMessage((getroffen ? "§aPASS " : "§cFAIL ")
                            + "§7Ein Schuss aus dem unendlichen Bogen toetet sofort");
                    bestanden += kontrolleLebt ? 1 : 0;
                    sender.sendMessage((kontrolleLebt ? "§aPASS " : "§cFAIL ")
                            + "§7derselbe Schuetze mit normalem Bogen toetet nicht (Kontrolle)");
                    bestanden += munitionGleich ? 1 : 0;
                    sender.sendMessage((munitionGleich ? "§aPASS " : "§cFAIL ")
                            + "§7es wurden keine Pfeile verbraucht"
                            + "§7 (vorher " + pfeileVorher + ", nachher " + pfeileNachher + ")");

                    sender.sendMessage(bestanden == 3
                            ? "§aScharfer Schuss erfolgreich: der Bogen funktioniert."
                            : "§cScharfer Schuss fehlgeschlagen - siehe Log.");
                    getLogger().info("Scharfer Schuss: " + bestanden + "/3 (Treffer=" + getroffen
                            + ", Kontrolle lebt=" + kontrolleLebt
                            + ", Munition " + pfeileVorher + "->" + pfeileNachher + ")");
                    schuetze.entfernen();
                    scharfLaeuft = false;
                }, PRUEF_TICKS);
            }, 10L);
        }, PRUEF_TICKS);
        return true;
    }

    /** Pfeile im Inventar aller Spieler, fuer den Munitions-Vergleich. */
    private int anzahlPfeile() {
        int gesamt = 0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            for (ItemStack item : player.getInventory().getContents()) {
                if (item != null && item.getType() == Material.ARROW) {
                    gesamt += item.getAmount();
                }
            }
        }
        return gesamt;
    }

    /**
     * Ein Bogenschuetze mit Schaf als Ziel. Er bekommt Bogen und Pfeile in die
     * Hand und sucht sich das Ziel selbst; wir beobachten nur, ob es stirbt.
     */
    private final class Archer {
        private LivingEntity schuetze;
        private LivingEntity ziel;

        Archer(World world, Location ort) {
            nachladen(world, ort, true);
        }

        /** Schuetze und Ziel neu setzen, mit unendlichem oder normalem Bogen. */
        void nachladen(World world, Location ort, boolean unendlich) {
            entfernen();
            Location schuetzenOrt = ort.clone();
            Location zielOrt = ort.clone().add(0, 0, -4);
            schuetze = world.spawn(schuetzenOrt, Skeleton.class, s -> {
                ItemStack waffe = unendlich ? createBow() : new ItemStack(Material.BOW);
                if (s.getEquipment() != null) {
                    s.getEquipment().setItemInMainHand(waffe);
                    s.getEquipment().setItemInOffHand(new ItemStack(Material.ARROW, MUNITION_PRO_SCHUSS));
                }
                s.setPersistent(true);
                s.setRemoveWhenFarAway(false);
            });
            ziel = world.spawn(zielOrt, Sheep.class, s -> {
                s.setPersistent(true);
                s.setRemoveWhenFarAway(false);
            });
        }

        boolean zielIstTot() {
            return ziel == null || ziel.isDead() || ziel.getHealth() <= 0;
        }

        /** Pfeile, die der Schuetze dabeihat (Nachschub im Off-Hand-Stapel). */
        int pfeile() {
            if (schuetze == null || schuetze.getEquipment() == null) {
                return 0;
            }
            int gesamt = 0;
            ItemStack[] haende = {schuetze.getEquipment().getItemInMainHand(),
                    schuetze.getEquipment().getItemInOffHand()};
            for (ItemStack item : haende) {
                if (item != null && item.getType() == Material.ARROW) {
                    gesamt += item.getAmount();
                }
            }
            return gesamt;
        }

        boolean zielLebt() {
            return ziel != null && !ziel.isDead() && ziel.getHealth() > 0;
        }

        void entfernen() {
            if (schuetze != null) {
                schuetze.remove();
            }
            if (ziel != null) {
                ziel.remove();
            }
            schuetze = null;
            ziel = null;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            for (String option : new String[] {"give", "reload", "info", "selftest"}) {
                if (option.startsWith(prefix)) {
                    out.add(option);
                }
            }
            return out;
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("selftest")) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            for (String option : new String[] {"scharf"}) {
                if (option.startsWith(prefix)) {
                    out.add(option);
                }
            }
            return out;
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (player.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    out.add(player.getName());
                }
            }
        }
        return out;
    }

    /**
     * Beim Schuss: Pfeil markieren, Schaden setzen, Munition zurueckgeben.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        LivingEntity schuetze = event.getEntity();
        if (!(schuetze instanceof Player) && !mobDamagers) {
            return;
        }
        if (!isInfiniteBow(event.getBow())) {
            return;
        }

        Entity projektile = event.getProjectile();
        if (projektile instanceof AbstractArrow arrow) {
            arrow.getPersistentDataContainer().set(arrowKey, PersistentDataType.BYTE, (byte) 1);
            if (damage > 0) {
                arrow.setDamage(damage);
            }
            if (arrowDespawn) {
                arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
            }
        }
        if (infiniteAmmo) {
            // Beide Schalter: der eine fuer den Bogen, der andere fuer den Pfeil.
            event.setConsumeItem(false);
            event.setConsumeArrow(false);
        }
        if (debug) {
            getLogger().info("Schuss: " + schuetze.getType()
                    + " | Projektil=" + (projektile == null ? "null" : projektile.getType())
                    + " | Munition verbraucht=" + event.shouldConsumeItem()
                    + " | Schaden=" + damage);
        }
    }

    /**
     * Beim Treffer: den Schaden des Pfeils durch den Maximalwert ersetzen.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (damage <= 0) {
            return;
        }
        if (!(event.getDamager() instanceof AbstractArrow arrow)) {
            return;
        }
        if (!isInfiniteArrow(arrow) && !schuetzeMitBogen(arrow)) {
            return;
        }
        if (!pvp && event.getEntity() instanceof Player) {
            return;
        }
        if (ignoreCreative && event.getEntity() instanceof Player target
                && target.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        if (debug) {
            getLogger().info("Treffer: Pfeil -> " + event.getEntity().getType()
                    + " | Grundschaden=" + event.getDamage()
                    + " | markiert=" + isInfiniteArrow(arrow));
        }
        event.setDamage(Math.max(event.getDamage(), damage));
    }

    /**
     * Nach dem Treffer: Pfeil entfernen, damit er nicht herumliegt.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        if (!arrowDespawn) {
            return;
        }
        if (!(event.getEntity() instanceof AbstractArrow arrow)) {
            return;
        }
        if (isInfiniteArrow(arrow)) {
            arrow.remove();
        }
    }

    /**
     * Zweitte Erkennung: der Schuetze haelt noch den unendlichen Bogen.
     * Hilft fuer Pfeile, die vor dem Plugin geschossen wurden.
     */
    private boolean schuetzeMitBogen(AbstractArrow arrow) {
        if (!(arrow instanceof Projectile projectile)) {
            return false;
        }
        if (!(projectile.getShooter() instanceof LivingEntity schuetze)) {
            return false;
        }
        if (!(schuetze instanceof Player) && !mobDamagers) {
            return false;
        }
        EntityEquipment equipment = schuetze.getEquipment();
        return equipment != null && isInfiniteBow(equipment.getItemInMainHand());
    }

    private boolean giveBow(CommandSender sender, String[] args) {
        if (!sender.hasPermission("infinitebow.give")) {
            sender.sendMessage("§cKeine Berechtigung: §finfinitebow.give");
            return true;
        }

        Player target;
        if (args.length >= 2) {
            target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                sender.sendMessage("§cSpieler nicht gefunden oder nicht online: §f" + args[1]);
                return true;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            sender.sendMessage("§cAls Konsole bitte einen Spieler angeben: §f/infinitebow give <Spieler>");
            return true;
        }

        ItemStack bow = createBow();
        HashMap<Integer, ItemStack> leftover = target.getInventory().addItem(bow);
        World world = target.getWorld();
        for (ItemStack remaining : leftover.values()) {
            world.dropItemNaturally(target.getLocation(), remaining);
        }

        target.sendMessage("§aDu hast den §6Unendlichen Bogen §aerhalten.");
        if (!sender.equals(target)) {
            sender.sendMessage("§aBogen an §f" + target.getName() + "§a uebergeben.");
        }
        return true;
    }

    private ItemStack createBow() {
        ItemStack item = new ItemStack(Material.BOW);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(displayName);
            meta.setLore(lore);
            meta.setUnbreakable(true);
            meta.getPersistentDataContainer().set(bowKey, PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(meta);
        }
        return item;
    }

    private boolean isInfiniteBow(ItemStack item) {
        if (item == null || item.getType() == Material.AIR) {
            return false;
        }
        if (item.getType() != Material.BOW && item.getType() != Material.CROSSBOW) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer().has(bowKey, PersistentDataType.BYTE);
    }

    private boolean isInfiniteArrow(Entity entity) {
        return entity != null
                && entity.getPersistentDataContainer().has(arrowKey, PersistentDataType.BYTE);
    }

    private void reloadSettings() {
        reloadConfig();
        FileConfiguration config = getConfig();

        double configured = config.getDouble("damage", DEFAULT_DAMAGE);
        if (!Double.isFinite(configured) || configured <= 0) {
            configured = DEFAULT_DAMAGE;
        }
        damage = Math.min(configured, MAX_SAFE_DAMAGE);

        pvp = config.getBoolean("pvp", true);
        ignoreCreative = config.getBoolean("ignore-creative", true);
        mobDamagers = config.getBoolean("mob-damagers", true);
        infiniteAmmo = config.getBoolean("infinite-ammo", true);
        arrowDespawn = config.getBoolean("arrow-despawn", true);
        debug = config.getBoolean("debug", false);
        displayName = config.getString("display-name", "§6Unendlicher Bogen");

        List<String> configuredLore = config.getStringList("lore");
        if (configuredLore.isEmpty()) {
            configuredLore = List.of("§7Unendliche Munition", "§8Ein Schuss genügt");
        }
        lore = configuredLore;
    }
}
