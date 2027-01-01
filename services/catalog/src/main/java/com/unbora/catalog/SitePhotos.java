package com.unbora.catalog;

import com.unbora.catalog.PlaceRepository.PhotoState;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;

/**
 * Acha a foto de um lugar no site que ele mesmo publicou. Nao usa servico pago.
 * Visita os sites aos poucos em segundo plano, e na hora quando alguem ve um lugar ainda nao visitado.
 */
@Service
class SitePhotos {

    private static final Logger log = LoggerFactory.getLogger(SitePhotos.class);
    private static final int PARALLEL = 6;
    private static final int MAX_QUEUE = 200;
    private static final int MAX_WAIT_SECONDS = 8;
    private static final int MAX_PAGE = 3_000_000;
    // a imagem vai para o celular de quem usa o app
    private static final int MAX_IMAGE = 1_500_000;
    private static final int MAX_CANDIDATES = 8;
    private static final int MAX_VISIT_SECONDS = 60;
    private static final int BATCH = 60;
    private static final int BACKGROUND = 4;

    /** Nesses enderecos a imagem de capa e a do perfil, e os termos nao permitem coleta. */
    private static final Pattern SOCIAL = Pattern.compile(
            "(^|\\.)(instagram|facebook|fb|linktr|tiktok|twitter|x|youtube|whatsapp|wa|ifood|google|goo|tripadvisor|fbcdn|cdninstagram|beacons|bio)\\.[a-z.]+$");
    private static final Pattern NOT_PHOTO = Pattern.compile(
            "logo|icon|favicon|sprite|banner|placeholder|avatar|selo|badge|whats|qr-?code|bandeira|payment|\\.svg|\\.gif"
                    // banco de imagem e foto padrao de plataforma de cardapio: nao mostram o lugar
                    + "|istock|shutterstock|adobe-?stock|depositphotos|dreamstime|gettyimages|unsplash|pexels|pixabay|freepik"
                    + "|cloudinary\\.com/simplemenu|dish\\.co/media/5d/5a/825462", Pattern.CASE_INSENSITIVE);

    private final PlaceRepository repository;
    private final SafeFetcher fetcher = new SafeFetcher();
    private final Map<String, CompletableFuture<Optional<String>>> visits = new ConcurrentHashMap<>();
    private final ExecutorService workers = new ThreadPoolExecutor(PARALLEL, PARALLEL, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(MAX_QUEUE), Thread.ofPlatform().daemon().factory());
    private final ScheduledExecutorService clock = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().factory());

    SitePhotos(PlaceRepository repository) {
        this.repository = repository;
    }

    /**
     * Foto de um lugar. Na primeira vez que alguem ve o lugar, visita o site e guarda a resposta, mesmo que seja "nao tem".
     * Se o site demora, quem pediu fica sem foto agora e a visita termina em segundo plano.
     */
    Optional<Photo> photoOf(String id) throws InterruptedException {
        PhotoState known = repository.photoState(id).orElse(null);
        if (known == null) return Optional.empty();
        if (known.website() == null || known.website().isBlank()) return Optional.ofNullable(known.photo());
        if (!known.due()) return Optional.ofNullable(known.photo());
        CompletableFuture<Optional<String>> visit = visit(known.website());
        // foto antiga continua valendo enquanto a nova visita corre
        if (known.photo() != null) return Optional.of(known.photo());
        try {
            return visit.get(MAX_WAIT_SECONDS, TimeUnit.SECONDS).map(url -> new Photo(url, null, null));
        } catch (ExecutionException | TimeoutException e) {
            return Optional.empty();
        }
    }

    /** Ocupa parte das vagas: as outras ficam para quem esta com o app aberto. */
    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT5S")
    void visitUnseenSites() throws InterruptedException {
        Map<String, CompletableFuture<Optional<String>>> running = new LinkedHashMap<>();
        for (String website : repository.unseenSites(BATCH)) {
            if (running.size() == BACKGROUND) finishOldest(running);
            running.put(website, visit(website));
        }
        while (!running.isEmpty()) finishOldest(running);
    }

    private void finishOldest(Map<String, CompletableFuture<Optional<String>>> running) throws InterruptedException {
        String website = running.keySet().iterator().next();
        try {
            running.remove(website).get(MAX_VISIT_SECONDS + 5, TimeUnit.SECONDS);
        } catch (ExecutionException | TimeoutException e) {
            // sem isto o mesmo site travaria o comeco da fila
            repository.postponePhotoCheck(website);
        }
    }

    /** Pedidos ao mesmo tempo para o mesmo site dividem uma visita. */
    private CompletableFuture<Optional<String>> visit(String website) {
        CompletableFuture<Optional<String>> mine = new CompletableFuture<>();
        CompletableFuture<Optional<String>> running = visits.putIfAbsent(website, mine);
        if (running != null) return running;
        try {
            Future<?> work = workers.submit(() -> {
                try {
                    Optional<String> photo = find(website);
                    repository.savePhoto(website, photo.orElse(null));
                    mine.complete(photo);
                } catch (Exception e) {
                    log.debug("Site {} nao respondeu: {}", website, e.toString());
                    repository.postponePhotoCheck(website);
                    mine.complete(Optional.empty());
                } finally {
                    visits.remove(website, mine);
                    mine.complete(Optional.empty());
                }
            });
            // um site que responde a conta-gotas nao pode prender a fila
            clock.schedule(() -> work.cancel(true), MAX_VISIT_SECONDS, TimeUnit.SECONDS);
        } catch (RejectedExecutionException e) {
            visits.remove(website, mine);
            mine.complete(Optional.empty());
        }
        return mine;
    }

    Optional<String> find(String website) throws IOException, InterruptedException {
        URI site;
        try {
            site = address(website);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        if (isSocial(site)) return Optional.empty();
        SafeFetcher.Body page = fetcher.get(site, "text/html", MAX_PAGE);
        if (isSocial(page.uri()) || !page.type().toLowerCase(Locale.ROOT).contains("html")) return Optional.empty();
        Document html = Jsoup.parse(new ByteArrayInputStream(page.bytes()), null, page.uri().toString());
        for (String candidate : candidates(html)) {
            if (isUsable(candidate)) return Optional.of(candidate);
        }
        return Optional.empty();
    }

    private boolean isUsable(String url) throws InterruptedException {
        try {
            return PhotoCheck.isPhoto(fetcher.get(URI.create(url), "image/webp,image/jpeg,image/png", MAX_IMAGE).bytes());
        } catch (IOException | IllegalArgumentException e) {
            return false;
        }
    }

    /** Primeiro a imagem que o site escolheu para ser compartilhada; depois as fotos da pagina, na ordem. */
    static List<String> candidates(Document html) {
        Set<String> urls = new LinkedHashSet<>();
        for (Element meta : html.select("meta[property=og:image], meta[property=og:image:secure_url], meta[name=twitter:image], meta[name=og:image]")) {
            add(urls, meta.absUrl("content"));
        }
        for (Element image : html.select("img")) {
            String hints = image.attr("alt") + " " + image.className() + " " + image.id();
            if (NOT_PHOTO.matcher(hints).find()) continue;
            for (String source : List.of("data-src", "data-lazy-src", "src")) {
                if (image.hasAttr(source)) add(urls, image.absUrl(source));
            }
        }
        return urls.stream().limit(MAX_CANDIDATES).toList();
    }

    private static void add(Set<String> urls, String url) {
        // o app so carrega imagem por https
        String secure = url.trim().replaceFirst("(?i)^http://", "https://").replace(" ", "%20");
        if (!secure.startsWith("https://") || secure.length() > 1000 || NOT_PHOTO.matcher(secure).find()) return;
        try {
            if (!isSocial(URI.create(secure))) urls.add(secure);
        } catch (IllegalArgumentException e) {
            // endereco invalido na pagina
        }
    }

    static URI address(String website) {
        // o campo aceita varios enderecos separados por ponto e virgula
        String first = website.split(";")[0].trim();
        return URI.create(first.matches("(?i)^https?://.*") ? first : "https://" + first);
    }

    static boolean isSocial(String link) {
        try {
            return isSocial(address(link));
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    static boolean isSocial(URI uri) {
        return uri.getHost() == null || SOCIAL.matcher(uri.getHost().toLowerCase(Locale.ROOT)).find();
    }
}
