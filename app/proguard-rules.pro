# Z-Type ProGuard Rules

# Keep the IME service
-keep class com.zooptype.ztype.engine.ZTypeIMEService { *; }

# Keep Room entities
-keep class com.zooptype.ztype.persistence.** { *; }

# Dictionary and concept assets are deserialized by field name.
-keep class com.zooptype.ztype.trie.DictionaryEntry { *; }
-keep class com.zooptype.ztype.trie.ConceptSuite { *; }
-keep class com.zooptype.ztype.trie.ConceptNode { *; }
