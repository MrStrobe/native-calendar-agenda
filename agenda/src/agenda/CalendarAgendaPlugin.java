package agenda;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import me.jxl.kiosk.plugins.KioskPlugin;
import me.jxl.kiosk.plugins.PluginHost;

public final class CalendarAgendaPlugin implements KioskPlugin {
    private volatile PluginHost host;
    private volatile Map<String,Object> settings = Collections.emptyMap();
    private ScheduledExecutorService timer;
    private long generation;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE, dd.MM.", Locale.GERMAN);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.GERMAN);

    @Override public synchronized void start(PluginHost h, Map<String,Object> s) {
        host = h;
        settings = new HashMap<>(s);
        timer = Executors.newSingleThreadScheduledExecutor();
        timer.scheduleWithFixedDelay(this::refresh, 0, 5, TimeUnit.MINUTES);
    }
    @Override public synchronized void configure(Map<String,Object> s) {
        settings = new HashMap<>(s);
        generation++;
        if (timer != null && !timer.isShutdown()) timer.execute(this::refresh);
    }
    @Override public void execute(String command, Map<String,Object> args) {}
    @Override public void onEvent(String event, Map<String,Object> payload) {}
    @Override public synchronized void stop() {
        generation++;
        host = null;
        if (timer != null) timer.shutdownNow();
    }
    private static Map<?,?> map(Object v) {
        return v instanceof Map ? (Map<?,?>) v : Collections.emptyMap();
    }
    private static String str(Object v) { return v == null ? "" : v.toString(); }
    private static String color(Object v, String fallback) {
        String s = str(v);
        return s.isEmpty() ? fallback : s;
    }
    private synchronized void refresh() {
        PluginHost h = host;
        if (h == null) return;
        long ticket = ++generation;
        Map<String,String> colors = new LinkedHashMap<>();
        String a = str(settings.get("first")), b = str(settings.get("second"));
        if (a.matches("calendar\\.[a-z0-9_]+")) colors.put(a,color(settings.get("firstColor"),"#4caf50"));
        if (b.matches("calendar\\.[a-z0-9_]+") && !colors.containsKey(b)) colors.put(b,color(settings.get("secondColor"),"#ab47bc"));
        if (colors.isEmpty()) { publish(h, Collections.emptyList(), "Bitte Kalender in den Plugin-Einstellungen auswählen."); return; }
        Map<String,Object> message = new HashMap<>();
        message.put("type","call_service");
        message.put("domain","calendar");
        message.put("service","get_events");
        message.put("target",Collections.singletonMap("entity_id",new ArrayList<>(colors.keySet())));
        message.put("service_data",Collections.singletonMap("duration",Collections.singletonMap("days",30)));
        message.put("return_response",true);
        try {
            h.haCall(message,(ok,data,error)-> {
                synchronized (this) {
                    if (host != h || ticket != generation) return;
                    if (!ok) { publish(h,Collections.emptyList(),"Kalender konnte nicht geladen werden."); return; }
                    Object response = map(data).get("response");
                    if (!(response instanceof Map)) { publish(h,Collections.emptyList(),"Unerwartete Kalenderantwort."); return; }
                    List<Map<String,Object>> events = new ArrayList<>();
                    ZoneId zone = ZoneId.systemDefault();
                    for (String id : colors.keySet()) {
                        Object raw = map(map(response).get(id)).get("events");
                        if (!(raw instanceof List)) { publish(h,Collections.emptyList(),"Kalenderantwort unvollständig."); return; }
                        for (Object value : (List<?>)raw) {
                            try {
                                Map<?,?> e = map(value);
                                if ("cancelled".equalsIgnoreCase(str(e.get("status")))) continue;
                                String start = str(e.get("start")), end = str(e.get("end"));
                                boolean allDay = start.length()==10;
                                ZonedDateTime from = parse(start,zone), to = parse(end,zone);
                                if (!to.isAfter(from) || !to.toInstant().isAfter(Instant.now())) continue;
                                Map<String,Object> row = new HashMap<>();
                                row.put("title",shorten(str(e.get("summary")).trim(),200));
                                row.put("place",shorten(str(e.get("location")).trim(),160));
                                row.put("color",colors.get(id));
                                row.put("start",from.toInstant().toEpochMilli());
                                row.put("end",to.toInstant().toEpochMilli());
                                row.put("allDay",allDay);
                                String when = DATE.format(from);
                                if (allDay) {
                                    LocalDate last=to.toLocalDate().minusDays(1);
                                    if (last.isAfter(from.toLocalDate())) when += " – "+DATE.format(last);
                                    when += " · Ganztägig";
                                } else {
                                    when += " · "+TIME.format(from)+" – ";
                                    if (!from.toLocalDate().equals(to.toLocalDate())) when += DATE.format(to)+" ";
                                    when += TIME.format(to);
                                }
                                row.put("when",when);
                                events.add(row);
                            } catch (RuntimeException ignored) { /* skip malformed event */ }
                        }
                    }
                    events.sort(Comparator.comparingLong(e -> ((Number)e.get("start")).longValue()));
                    if (events.size()>60) events = new ArrayList<>(events.subList(0,60));
                    publish(h,events,events.isEmpty()?"Keine anstehenden Termine":"");
                }
            });
        } catch (RuntimeException error) { if (host==h) publish(h,Collections.emptyList(),"Kalenderabfrage fehlgeschlagen."); }
    }
    private static ZonedDateTime parse(String value,ZoneId zone) {
        if (value.length()==10) return LocalDate.parse(value).atStartOfDay(zone);
        return OffsetDateTime.parse(value).atZoneSameInstant(zone);
    }
    private static String shorten(String s,int max) {
        return s.codePointCount(0,s.length())<=max?s:s.substring(0,s.offsetByCodePoints(0,max))+"…";
    }
    private static void publish(PluginHost h,List<?> events,String status) {
        Map<String,Object> data = new HashMap<>();
        data.put("events",events);
        data.put("status",status);
        h.publishCardData("agenda",data);
    }
}
