package bms.processed;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ExactSaleIdentityTest {
    public static class Key {
        public boolean matches(ItemStack item) { return true; }
        public boolean isMmo() { return false; }
        public boolean isEco() { return false; }
        public static boolean isPlainVanilla(ItemStack item) { return true; }
    }
    @Test void namedModelCannotSellAsPlainPaperEvenWhenLegacyMatcherAcceptsIt() {
        ItemStack item = mock(ItemStack.class); ItemMeta meta = mock(ItemMeta.class);
        when(item.getItemMeta()).thenReturn(meta); when(meta.hasItemModel()).thenReturn(true);
        assertFalse(FixedPriceVerification.exactMatches(new Key(), item));
    }
    @Test void plainVanillaItemKeepsItsShopPriceLookup() {
        ItemStack item = mock(ItemStack.class); ItemMeta meta = mock(ItemMeta.class);
        when(item.getItemMeta()).thenReturn(meta); when(meta.hasItemModel()).thenReturn(false);
        assertTrue(FixedPriceVerification.exactMatches(new Key(), item));
    }
}
