package com.pleysje.web;

import com.pleysje.domain.Ammo;
import com.pleysje.domain.Enums.AmmoKind;
import com.pleysje.domain.Enums.ComponentType;
import com.pleysje.domain.ReloadComponent;
import com.pleysje.domain.ReloadRecipe;
import com.pleysje.repo.AmmoRepository;
import com.pleysje.repo.ReloadComponentRepository;
import com.pleysje.repo.ReloadRecipeRepository;
import com.pleysje.security.CurrentUser;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Factory ammunition, reloaded batches, reloading components and load recipes. */
@RestController
public class AmmoController {

    private final AmmoRepository ammo;
    private final ReloadComponentRepository components;
    private final ReloadRecipeRepository recipes;
    private final CurrentUser current;

    public AmmoController(AmmoRepository ammo, ReloadComponentRepository components, ReloadRecipeRepository recipes,
                          CurrentUser current) {
        this.ammo = ammo;
        this.components = components;
        this.recipes = recipes;
        this.current = current;
    }

    // ---------------- ammunition ----------------

    @GetMapping("/api/ammo")
    public List<Ammo> listAmmo() {
        return ammo.findByOwnerIdOrderByCalibreAscBrandAsc(current.id());
    }

    @PostMapping("/api/ammo")
    public Ammo createAmmo(@RequestBody Ammo in) {
        in.id = null;
        in.ownerId = current.id();
        validate(in);
        return ammo.save(in);
    }

    @PutMapping("/api/ammo/{id}")
    public Ammo updateAmmo(@PathVariable Long id, @RequestBody Ammo in) {
        Ammo old = ammo.findByIdAndOwnerId(id, current.id()).orElseThrow(ApiException::notFound);
        in.id = old.id;
        in.ownerId = old.ownerId;
        in.createdAt = old.createdAt;
        validate(in);
        return ammo.save(in);
    }

    @DeleteMapping("/api/ammo/{id}")
    public ResponseEntity<Void> deleteAmmo(@PathVariable Long id) {
        ammo.delete(ammo.findByIdAndOwnerId(id, current.id()).orElseThrow(ApiException::notFound));
        return ResponseEntity.noContent().build();
    }

    /** Takes rounds out of stock (e.g. after shooting). */
    @PostMapping("/api/ammo/{id}/consume")
    public Ammo consume(@PathVariable Long id, @RequestBody Map<String, Integer> body) {
        Ammo a = ammo.findByIdAndOwnerId(id, current.id()).orElseThrow(ApiException::notFound);
        int rounds = body.getOrDefault("rounds", 0);
        if (rounds <= 0) {
            throw ApiException.bad("rounds_invalid", "Number of rounds must be positive");
        }
        a.quantity = Math.max(0, a.quantity - rounds);
        return ammo.save(a);
    }

    private static void validate(Ammo a) {
        if (a.kind == null) {
            a.kind = AmmoKind.FACTORY;
        }
        if (a.calibre == null || a.calibre.isBlank()) {
            throw ApiException.bad("required", "Calibre is required");
        }
        if (a.quantity < 0) {
            a.quantity = 0;
        }
    }

    // ---------------- components ----------------

    @GetMapping("/api/reloading/components")
    public List<ReloadComponent> listComponents() {
        return components.findByOwnerIdOrderByTypeAscNameAsc(current.id());
    }

    @PostMapping("/api/reloading/components")
    public ReloadComponent createComponent(@RequestBody ReloadComponent in) {
        in.id = null;
        in.ownerId = current.id();
        validate(in);
        return components.save(in);
    }

    @PutMapping("/api/reloading/components/{id}")
    public ReloadComponent updateComponent(@PathVariable Long id, @RequestBody ReloadComponent in) {
        ReloadComponent old = components.findByIdAndOwnerId(id, current.id()).orElseThrow(ApiException::notFound);
        in.id = old.id;
        in.ownerId = old.ownerId;
        in.createdAt = old.createdAt;
        validate(in);
        return components.save(in);
    }

    @DeleteMapping("/api/reloading/components/{id}")
    public ResponseEntity<Void> deleteComponent(@PathVariable Long id) {
        components.delete(components.findByIdAndOwnerId(id, current.id()).orElseThrow(ApiException::notFound));
        return ResponseEntity.noContent().build();
    }

    private static void validate(ReloadComponent c) {
        if (c.type == null || c.name == null || c.name.isBlank()) {
            throw ApiException.bad("required", "Type and name are required");
        }
        if (c.unit == null || !List.of("pcs", "gr", "g", "kg", "lb").contains(c.unit)) {
            c.unit = c.type == ComponentType.POWDER ? "g" : "pcs";
        }
        if (c.quantity == null || c.quantity.signum() < 0) {
            c.quantity = BigDecimal.ZERO;
        }
    }

    // ---------------- recipes (reloading list) ----------------

    @GetMapping("/api/reloading/recipes")
    public List<ReloadRecipe> listRecipes() {
        return recipes.findByOwnerIdOrderByCalibreAscNameAsc(current.id());
    }

    @PostMapping("/api/reloading/recipes")
    public ReloadRecipe createRecipe(@RequestBody ReloadRecipe in) {
        in.id = null;
        in.ownerId = current.id();
        validate(in);
        return recipes.save(in);
    }

    @PutMapping("/api/reloading/recipes/{id}")
    public ReloadRecipe updateRecipe(@PathVariable Long id, @RequestBody ReloadRecipe in) {
        ReloadRecipe old = recipes.findByIdAndOwnerId(id, current.id()).orElseThrow(ApiException::notFound);
        in.id = old.id;
        in.ownerId = old.ownerId;
        in.createdAt = old.createdAt;
        validate(in);
        return recipes.save(in);
    }

    @DeleteMapping("/api/reloading/recipes/{id}")
    public ResponseEntity<Void> deleteRecipe(@PathVariable Long id) {
        recipes.delete(recipes.findByIdAndOwnerId(id, current.id()).orElseThrow(ApiException::notFound));
        return ResponseEntity.noContent().build();
    }

    private static void validate(ReloadRecipe r) {
        if (r.name == null || r.name.isBlank() || r.calibre == null || r.calibre.isBlank()) {
            throw ApiException.bad("required", "Name and calibre are required");
        }
    }

    // ---------------- loading a batch ----------------

    public record BatchRequest(Long recipeId, int quantity, Long powderId, Long primerId, Long bulletId, Long caseId,
                               String lot, LocalDate loadedOn, String storageLocation) {
    }

    /**
     * Records a batch of reloads from a recipe and takes the components out of stock:
     * primers and bullets per piece, powder by charge weight (converted to the stock unit). Cases are re-used, not consumed.
     */
    @PostMapping("/api/reloading/batches")
    @Transactional
    public Ammo batch(@RequestBody BatchRequest req) {
        Long me = current.id();
        ReloadRecipe r = recipes.findByIdAndOwnerId(req.recipeId(), me).orElseThrow(ApiException::notFound);
        if (req.quantity() <= 0) {
            throw ApiException.bad("quantity_invalid", "Quantity must be positive");
        }
        takePieces(me, req.primerId(), req.quantity());
        takePieces(me, req.bulletId(), req.quantity());
        if (req.powderId() != null && r.chargeGr != null) {
            ReloadComponent powder = components.findByIdAndOwnerId(req.powderId(), me).orElseThrow(ApiException::notFound);
            BigDecimal grains = r.chargeGr.multiply(BigDecimal.valueOf(req.quantity()));
            BigDecimal used = switch (powder.unit) {
                case "g" -> grains.multiply(new BigDecimal("0.06479891"));
                case "kg" -> grains.multiply(new BigDecimal("0.00006479891"));
                case "lb" -> grains.divide(new BigDecimal("7000"), 6, RoundingMode.HALF_UP);
                default -> grains;
            };
            powder.quantity = powder.quantity.subtract(used).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
            components.save(powder);
        }
        Ammo a = new Ammo();
        a.ownerId = me;
        a.kind = AmmoKind.RELOAD;
        a.calibre = r.calibre;
        a.product = r.name;
        a.recipeId = r.id;
        a.bulletType = r.bullet;
        a.bulletWeightGr = r.bulletWeightGr;
        a.powder = r.powder;
        a.chargeGr = r.chargeGr;
        a.primer = r.primer;
        a.caseInfo = r.caseInfo;
        a.oalMm = r.oalMm;
        a.quantity = req.quantity();
        a.lot = req.lot();
        a.loadedOn = req.loadedOn() == null ? LocalDate.now() : req.loadedOn();
        a.storageLocation = req.storageLocation();
        return ammo.save(a);
    }

    private void takePieces(Long me, Long componentId, int n) {
        if (componentId == null) {
            return;
        }
        ReloadComponent c = components.findByIdAndOwnerId(componentId, me).orElseThrow(ApiException::notFound);
        c.quantity = c.quantity.subtract(BigDecimal.valueOf(n)).max(BigDecimal.ZERO);
        components.save(c);
    }
}
