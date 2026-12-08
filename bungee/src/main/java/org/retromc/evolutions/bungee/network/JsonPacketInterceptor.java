package org.retromc.evolutions.bungee.network;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import net.md_5.bungee.netty.PacketWrapper;
import net.md_5.bungee.protocol.packet.Packet1Login;
import org.retromc.evolutions.bungee.EvolutionClientControlBungee;
import org.retromc.evolutions.bungee.Session;
import org.retromc.evolutions.bungee.packets.Packet221JsonEvent;
import org.retromc.evolutions.core.events.JsonEvent;
import org.retromc.evolutions.core.events.JsonEventRegistry;
import org.retromc.evolutions.core.events.v1.CookieResponseEvent;
import org.retromc.evolutions.core.events.v1.HandshakeResponseEvent;
import org.retromc.evolutions.core.protocol.ConnectionType;

import java.util.logging.Level;

/**
 * Sits on a client's channel in front of the proxy's packet handler.
 * <ul>
 *     <li>Holds a Beta Evolutions V2 client's login packet until the client answers the proxy's handshake, so the
 *     client version is known by LoginEvent and PostLoginEvent.</li>
 *     <li>Takes the 221 packets that answer the proxy (its handshake, its cookie requests) out of the stream. All
 *     other 221 packets go on to the backend unchanged.</li>
 * </ul>
 * Everything except {@link #releaseLogin()} and {@link #shutdown()} runs on the channel's event loop.
 */
public class JsonPacketInterceptor extends ChannelInboundHandlerAdapter {

    public static final String NAME = "ecc-json-interceptor";

    private final EvolutionClientControlBungee plugin;
    private final Session session;

    private ChannelHandlerContext ctx;
    private boolean loginSeen;
    private PacketWrapper heldLogin; // Event loop only

    public JsonPacketInterceptor(EvolutionClientControlBungee plugin, Session session) {
        this.plugin = plugin;
        this.session = session;
    }

    @Override
    public void handlerAdded(ChannelHandlerContext ctx) {
        this.ctx = ctx;
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
        if (msg instanceof PacketWrapper) {
            PacketWrapper wrapper = (PacketWrapper) msg;

            if (wrapper.packet instanceof Packet1Login && !loginSeen) {
                loginSeen = true;
                // Poseidon owns the top bit of the connection type byte, mask it off like the Bukkit side does
                int connectionType = ((Packet1Login) wrapper.packet).getDimension() & 0x7F;
                if (connectionType == ConnectionType.BETA_EVOLUTIONS_V2) {
                    heldLogin = wrapper;
                    plugin.getSessions().startHandshake(session, this::releaseLogin);
                    return;
                }
                plugin.getSessions().markNonEvolutions(session);
            } else if (wrapper.packet instanceof Packet221JsonEvent && (session.isAwaitingHandshake() || plugin.getCookieService().hasPending(session.getUuid()))) {
                if (claim((Packet221JsonEvent) wrapper.packet)) {
                    wrapper.trySingleRelease();
                    return;
                }
            }
        }
        ctx.fireChannelRead(msg);
    }

    private boolean claim(Packet221JsonEvent packet) {
        JsonEvent event = JsonEventRegistry.decode(packet.jsonString);
        if (event instanceof HandshakeResponseEvent) {
            if (plugin.getSessions().claimHandshake(session, (HandshakeResponseEvent) event)) {
                releaseLogin();
                return true;
            }
        } else if (event instanceof CookieResponseEvent) {
            return plugin.getCookieService().handleResponse(session.getUuid(), (CookieResponseEvent) event);
        }
        return false;
    }

    /** Lets the held login continue into the proxy's login handling. Safe from any thread. */
    public void releaseLogin() {
        if (ctx == null) {
            return;
        }
        ctx.executor().execute(() -> {
            PacketWrapper held = heldLogin;
            heldLogin = null;
            if (held == null) {
                return;
            }
            if (ctx.channel().isActive()) {
                ctx.fireChannelRead(held);
            } else {
                held.trySingleRelease();
            }
        });
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        // Let the proxy fire PlayerDisconnectEvent first, so plugins can still read the status there
        super.channelInactive(ctx);

        if (heldLogin != null) {
            heldLogin.trySingleRelease();
            heldLogin = null;
        }
        if (session.handshakeTimeoutTask() != null) {
            session.handshakeTimeoutTask().cancel();
        }
        // A duplicate login with the UUID of an online player is not the registered session and must not end theirs
        if (plugin.getSessions().remove(session)) {
            plugin.getCookieService().onSessionEnd(session.getUuid());
        }
    }

    /**
     * Plugin disable: finishes a held login, fails pending cookie requests and takes this handler off the channel.
     */
    public void shutdown() {
        if (ctx == null) {
            return;
        }
        if (plugin.getSessions().abortHandshake(session)) {
            releaseLogin();
        }
        plugin.getCookieService().onSessionEnd(session.getUuid());
        ctx.executor().execute(() -> {
            try {
                ctx.pipeline().remove(this);
            } catch (Exception e) {
                plugin.getLogger().log(Level.FINE, "Interceptor already gone", e);
            }
        });
    }
}
