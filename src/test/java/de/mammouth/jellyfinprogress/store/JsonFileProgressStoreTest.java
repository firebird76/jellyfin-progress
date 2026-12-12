package de.mammouth.jellyfinprogress.store;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jellyfinprogress.model.ProgressRecord;
import jellyfinprogress.store.JsonFileProgressStore;

import java.nio.file.Path;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;
class JsonFileProgressStoreTest {
 @TempDir Path temp;
 @Test void upsertPersistsAndReplacesSameUserAndItem() throws Exception {
  var store=new JsonFileProgressStore(temp.resolve("nested/progress.json"));
  var first=new ProgressRecord("u1","User","i1","Film",100,false,Instant.parse("2026-01-01T00:00:00Z"));
  var updated=new ProgressRecord("u1","User","i1","Film",200,true,Instant.parse("2026-01-01T00:01:00Z"));
  store.upsert(first); store.upsert(updated);
  var reopened=new JsonFileProgressStore(temp.resolve("nested/progress.json"));
  assertEquals(1,reopened.all().size()); assertEquals(200,reopened.all().get(0).positionTicks()); assertTrue(reopened.all().get(0).paused());
 }
 @Test void keepsDifferentUsersSeparate() throws Exception {
  var store=new JsonFileProgressStore(temp.resolve("progress.json"));
  store.upsert(new ProgressRecord("u1",null,"i1","Film",1,false,Instant.now()));
  store.upsert(new ProgressRecord("u2",null,"i1","Film",2,false,Instant.now()));
  assertEquals(2,store.all().size());
 }
}
