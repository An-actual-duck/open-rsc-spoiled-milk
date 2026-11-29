package com.openrsc.server.combat;

import com.openrsc.server.constants.AppearanceId;
import com.openrsc.server.constants.ItemId;
import com.openrsc.server.external.ItemDefinition;
import com.openrsc.server.external.WhiteEquipmentAppearances;
import com.openrsc.server.model.PlayerAppearance;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.external.HeldEquipmentFamilies;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

public final class HeldEquipmentAppearanceFixture {
 public static void main(String[] args) throws Exception {
  try (CurrentCombatHarness h = new CurrentCombatHarness()) {
   Object handler = h.server().getEntityHandler();
   for(int id:new int[]{144,2215,2216,2217,2218,2219,2220,2221,2222,2223,3272})
    check(h.server().getEntityHandler().getItemDef(id).getAppearanceId()==1042,"unchanged shears appearance "+id);
   Method apply = handler.getClass().getDeclaredMethod("applyHeldEquipmentAppearanceOverrides"); apply.setAccessible(true);
   Method applyWhite = handler.getClass().getDeclaredMethod("applyWhiteEquipmentAppearances");
   applyWhite.setAccessible(true);
   Map<Integer, Integer> whiteByItem = new HashMap<>();
   for (WhiteEquipmentAppearances white : WhiteEquipmentAppearances.values()) {
    int id = white.appearance.id();
    check(WhiteEquipmentAppearances.forAppearance(id) == white, "White alias wire slot " + id);
    check(WhiteEquipmentAppearances.forClient(id, 10065, true, true) == id, "modern White wire alias " + id);
    check(WhiteEquipmentAppearances.forClient(id, 10064, true, true) < 1193, "older custom fallback " + id);
    check(WhiteEquipmentAppearances.forClient(id, 235, false, false) == white.classicAppearance,
     "historical client silhouette " + id);
    if (white.item != null) {
     whiteByItem.put(white.item.id(), id);
    }
   }
   whiteByItem.put(ItemId.WHITE_PLATE_MAIL_TOP.id(), AppearanceId.SILVER_WHITE_PLATE_BODY.id());
   for (Map.Entry<Integer, Integer> entry : whiteByItem.entrySet()) {
    check(h.server().getEntityHandler().getItemDef(entry.getKey()).getAppearanceId() == entry.getValue(),
     "authoritative White catalog ID " + entry.getKey());
   }
   check(h.server().getEntityHandler().getItemDef(3422).getAppearanceId() == 1109, "coated White axe wire slot");
   check(h.server().getEntityHandler().getItemDef(3454).getAppearanceId() == 1182, "coated White scimitar wire slot");
   Player player = h.player("White knight", 100, 100);
   Method resolveBody = Player.class.getDeclaredMethod("resolveBodyAppearance", int.class, int.class);
   resolveBody.setAccessible(true);
   player.getSettings().setAppearance(new PlayerAppearance(0, 0, 0, 0, 4, AppearanceId.FEMALE_BODY.id()));
   check((int) resolveBody.invoke(player, AppearanceId.SLOT_SHIRT, AppearanceId.SILVER_WHITE_PLATE_BODY.id())
    == AppearanceId.SILVER_WHITE_FEMALE_PLATE_BODY.id(), "White female plate appearance");
   Map<Integer, Map<String,Object>> original = new HashMap<>();
   for (HeldEquipmentFamilies.Mapping m : HeldEquipmentFamilies.MAPPINGS) {
    ItemDefinition item = h.server().getEntityHandler().getItemDef(m.itemId);
    check(item.getAppearanceId() == whiteByItem.getOrDefault(m.itemId, m.appearanceId), "effective enabled appearance " + m.itemId);
    original.put(m.itemId, fields(item));
   }
   int[] preserved = {1996,2007,2018,2029,2200,2201,2202,2203,2001,2012,2023,2034,
    3349,3350,3351,3352,3353,3354,3355,1987,2047,2048,2049,3268};
   Map<Integer,Integer> before = new HashMap<>();
   for (int id : preserved) before.put(id,h.server().getEntityHandler().getItemDef(id).getAppearanceId());
   for (boolean custom : new boolean[]{false,true}) {
    h.server().getConfig().WANT_CUSTOM_SPRITES = custom; apply.invoke(handler); applyWhite.invoke(handler);
    for (HeldEquipmentFamilies.Mapping m : HeldEquipmentFamilies.MAPPINGS) {
     ItemDefinition item = h.server().getEntityHandler().getItemDef(m.itemId);
     int fallback = custom ? m.appearanceId : m.fallbackAppearance;
     check(item.getAppearanceId() == whiteByItem.getOrDefault(m.itemId, fallback), "mode appearance " + m.itemId);
     check(original.get(m.itemId).equals(fields(item)), "gameplay metadata changed " + m.itemId);
    }
    for (int id : preserved) check(before.get(id) == h.server().getEntityHandler().getItemDef(id).getAppearanceId(), "unrelated item changed " + id);
   }
   h.server().getConfig().WANT_MYWORLD = false;
   h.server().getConfig().WANT_CUSTOM_SPRITES = false;
   apply.invoke(handler); applyWhite.invoke(handler);
   for (HeldEquipmentFamilies.Mapping m : HeldEquipmentFamilies.MAPPINGS) {
    int fallback = m.itemId >= 1900 ? m.appearanceId : m.fallbackAppearance;
    check(h.server().getEntityHandler().getItemDef(m.itemId).getAppearanceId() == whiteByItem.getOrDefault(m.itemId, fallback), "profile isolation " + m.itemId);
   }
   h.server().getConfig().WANT_MYWORLD = true;
   h.server().getConfig().WANT_CUSTOM_SPRITES = true;
   apply.invoke(handler); applyWhite.invoke(handler);
   java.util.List<com.openrsc.server.avatargenerator.AvatarFormat.AnimationDef> avatarBases = new ArrayList<>();
   for (HeldEquipmentFamilies.Definition d : HeldEquipmentFamilies.DEFINITIONS)
    avatarBases.add(new com.openrsc.server.avatargenerator.AvatarFormat.AnimationDef(d.family,"equipment",0,0,true,false,42));
   for (HeldEquipmentFamilies.Definition d : HeldEquipmentFamilies.DEFINITIONS) {
    com.openrsc.server.avatargenerator.AvatarFormat.AnimationDef animation =
     com.openrsc.server.avatargenerator.HeldEquipmentAvatarAnimations.resolve(avatarBases,d.appearanceId-1);
    check(d.family.equals(animation.getName()), "avatar family");
    check(animation.getGrayMask()==d.mask && animation.getNumber()==42, "avatar palette/base frame binding");
   }
   check(com.openrsc.server.avatargenerator.HeldEquipmentAvatarAnimations.resolve(avatarBases,0)==avatarBases.get(0), "legacy avatar definition retained");
   System.out.println("PASS held appearances: 36 effective mappings, classic fallbacks, MyWorld isolation, White aliases and female plate, gameplay invariance, preserved Slayer/knife/pickaxe/hatchet mappings, 21 avatar variants");
  }
 }
 private static Map<String,Object> fields(ItemDefinition item) throws Exception {
  Map<String,Object> result=new TreeMap<>();
  for(Class<?> type=item.getClass();type!=Object.class;type=type.getSuperclass()) for(Field field:type.getDeclaredFields()) {
   if(Modifier.isStatic(field.getModifiers())||field.getName().equals("appearanceID")||field.getName().equals("appearanceId"))continue;
   field.setAccessible(true);Object value=field.get(item);
   result.put(field.getName(), value instanceof Object[]?Arrays.deepToString((Object[])value):value);
  }
  return result;
 }
 private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
}
