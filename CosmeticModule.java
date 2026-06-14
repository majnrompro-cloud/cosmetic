package sweetie.evaware.client.features.modules.render.cosmetic;

import lombok.Getter;
import net.minecraft.client.MinecraftClient;
import sweetie.evaware.api.event.Listener;
import sweetie.evaware.api.event.events.client.TickEvent;
import sweetie.evaware.api.module.Category;
import sweetie.evaware.api.module.Module;
import sweetie.evaware.api.module.ModuleRegister;
import sweetie.evaware.api.module.setting.RunSetting;
import sweetie.evaware.api.system.backend.SharedClass;
import sweetie.evaware.client.services.NotificationManager;

@ModuleRegister(name = "Cosmetic", category = Category.RENDER)
public class CosmeticModule extends Module {
    @Getter
    private static final CosmeticModule instance = new CosmeticModule();

    private final RunSetting openGui = new RunSetting("Open GUI").value(() ->
            MinecraftClient.getInstance().execute(() ->
                    MinecraftClient.getInstance().setScreen(new ScreenCosmetic())));

    private final RunSetting openFolder = new RunSetting("Open cosmetics folder")
            .value(CosmeticRepository::openCosmeticsFolder);

    private final RunSetting refreshCatalog = new RunSetting("Refresh catalog").value(() -> {
        CosmeticManager.getInstance().init();
        NotificationManager.getInstance().notify(
                "Models " + CosmeticRepository.getInstance().all().size() + " loaded",
                NotificationManager.NotificationType.MODULE
        );
    });

    private final RunSetting importFigura = new RunSetting("Import from Figura").value(() -> {
        int count = CosmeticRepository.getInstance().importFiguraAvatars();
        CosmeticManager.getInstance().init();
        NotificationManager.getInstance().notify(
                "Import +" + count + " cosmetics",
                NotificationManager.NotificationType.MODULE
        );
    });

    public CosmeticModule() {
        addSettings(openGui, openFolder, refreshCatalog, importFigura);
        CosmeticManager.getInstance().init();
    }

    @Override
    public void onEnable() {
        CosmeticManager.getInstance().init();
    }

    @Override
    public void onDisable() {
        CosmeticManager mgr = CosmeticManager.getInstance();
        mgr.setActiveModel(null);
        mgr.setActivePet(null);
        mgr.setActiveAccessory(null);
    }

    @Override
    public void onEvent() {
        addEvents(TickEvent.getInstance().subscribe(new Listener<>(event -> {
            if (!isEnabled() || !CosmeticManager.getInstance().hasAnyActive()) return;
            if (SharedClass.player() == null) return;
            CosmeticManager.getInstance().getAnimator().tick(SharedClass.player());
        })));
    }
}
