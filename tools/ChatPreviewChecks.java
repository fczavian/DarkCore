package me.better.darkcore.chats;

import java.util.Map;
import java.util.jar.JarFile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.yaml.snakeyaml.Yaml;

public class ChatPreviewChecks {
   public static void main(String[] args) throws Exception {
      assert !ChatPreviews.contains("[items] [ecx] inventory");
      assert ChatPreviews.mark("[INV]").equals(ChatPreviews.mark("[inventory]"));
      assert ChatPreviews.mark("[inv/inventory]").equals(ChatPreviews.mark("[INV]"));
      assert ChatPreviews.mark("[ec]".repeat(6)).endsWith("[ec]");
      assert ChatPreviews.mark("\uE101[ping]").equals(ChatPreviews.mark("[PING]"));
      assert ChatPreviews.pageSize(9,0)==18;
      assert ChatPreviews.pageSize(27,0)==36;
      assert ChatPreviews.pageSize(45,0)==54;
      assert ChatPreviews.pageSize(64,0)==54 && ChatPreviews.pageSize(64,1)==36;
      assert ChatPreviews.pageSize(46,1)==18;
      assert PlainTextComponentSerializer.plainText().serialize(ChatPreviews.ping(210)).equals("[210 ms]");
      String marked = ChatPreviews.mark("A [ItEm] [EC] [inv] [inventory] [ping]!");
      var item = Component.text("Sword").clickEvent(ClickEvent.runCommand("/darkcore:chatpreview test"))
         .hoverEvent(Component.text("Tooltip"));
      Map<String, Component> parts = Map.of(ChatPreviews.mark("[item]"),item, ChatPreviews.mark("[ec]"), Component.text("Chest"),
         ChatPreviews.mark("[inv]"), Component.text("Bag"), ChatPreviews.mark("[ping]"), ChatPreviews.ping(32));
      var gradient = new StringBuilder();
      for (int i=0;i<marked.length();i++) gradient.append(i%2==0 ? "§a" : "§6").append(marked.charAt(i));
      var formatted = LegacyComponentSerializer.legacySection().deserialize(gradient.toString());
      var result = ChatPreviews.expand(formatted,parts);
      assert PlainTextComponentSerializer.plainText().serialize(result).equals("A Sword Chest Bag Bag [32 ms]!");
      int interactive = 0;
      for (var part : result.iterable(net.kyori.adventure.text.ComponentIteratorType.DEPTH_FIRST)) {
         if (part.clickEvent() == null) continue;
         assert item.clickEvent().equals(part.clickEvent());
         assert item.hoverEvent().equals(part.hoverEvent());
         assert PlainTextComponentSerializer.plainText().serialize(part).equals("Sword");
         interactive++;
      }
      assert interactive == 1 : result;
      try (var jar = new JarFile(args[0]); var stream = jar.getInputStream(jar.getEntry("plugin.yml"))) {
         Map<?,?> yaml = new Yaml().load(stream);
         var commands = (Map<?,?>)yaml.get("commands");
         var permissions = (Map<?,?>)yaml.get("permissions");
         assert "darkcore.chats.preview".equals(((Map<?,?>)commands.get("chatpreview")).get("permission"));
         assert Boolean.TRUE.equals(((Map<?,?>)permissions.get("darkcore.chats.preview")).get("default"));
      }
      System.out.println("Chat aliases, limits, gradients, hover/click components and permission checks passed");
   }
}
