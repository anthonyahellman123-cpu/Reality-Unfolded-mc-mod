package com.anthonyahellman.realityunfolded.item;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

class CreativeTabAssetsTest {
    private static final String ROOT = "/assets/reality_unfolded/";

    @Test void sigilOverridesOnlyTheTaggedBookAndHasARealTexture() throws Exception {
        try (InputStream original = getClass().getResourceAsStream(ROOT + "models/item/grimoire.json");
             InputStream sigil = getClass().getResourceAsStream(ROOT + "models/item/void_sigil.json");
             InputStream texture = getClass().getResourceAsStream(ROOT + "textures/item/void_sigil.png")) {
            assertNotNull(original);
            assertNotNull(sigil);
            assertNotNull(texture);
            var book = JsonParser.parseReader(new InputStreamReader(original, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals("minecraft:item/book", book.getAsJsonObject("textures").get("layer0").getAsString());
            var override = book.getAsJsonArray("overrides").get(0).getAsJsonObject();
            assertEquals(ModCreativeTabs.VOID_SIGIL_MODEL_DATA,
                override.getAsJsonObject("predicate").get("custom_model_data").getAsInt());
            assertEquals("reality_unfolded:item/void_sigil", override.get("model").getAsString());
            var model = JsonParser.parseReader(new InputStreamReader(sigil, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals("reality_unfolded:item/void_sigil", model.getAsJsonObject("textures").get("layer0").getAsString());
            var image = ImageIO.read(texture);
            assertNotNull(image);
            assertEquals(16, image.getWidth());
            assertEquals(16, image.getHeight());
            assertEquals(0, image.getRGB(0, 0) >>> 24);
            assertEquals(255, image.getRGB(8, 8) >>> 24);
        }
    }
}
