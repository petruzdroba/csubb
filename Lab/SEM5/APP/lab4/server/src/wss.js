import WebSocket from "ws";
import jwt from "jsonwebtoken";
import { jwtConfig } from "./utils.js";

let wss;

export const initWss = value => {
    wss = value;

    wss.on("connection", ws => {
        console.log("[WS] Client connected");

        ws.on("message", message => {
            try {
                const { type, payload } = JSON.parse(message);

                if (type !== "authorization" || !payload?.token) {
                    console.log("[WS] Invalid authorization message");
                    ws.close(1008, "Invalid authorization");
                    return;
                }

                ws.user = jwt.verify(payload.token, jwtConfig.secret);

                console.log(`[WS] Authenticated: ${ws.user.username}, userId=${ws.user._id}`);
            } catch (err) {
                console.log("[WS] Authentication failed:", err.message);
                ws.close(1008, "Authentication failed");
            }
        });

        ws.on("close", () => {
            console.log("[WS] Client disconnected");
        });

        ws.on("error", err => {
            console.log("[WS] Socket error:", err.message);
        });
    });
};

export const broadcast = (userId, data) => {
    console.log(`[WS] Broadcast requested: type=${data.type}, userId=${userId}`);

    if (!wss) {
        console.log("[WS] ERROR: WebSocket server not initialized");
        return;
    }

    let open = 0;
    let authenticated = 0;
    let matched = 0;

    wss.clients.forEach(client => {
        if (client.readyState === WebSocket.OPEN) {
            open++;
        }

        if (client.user) {
            authenticated++;

            if (String(client.user._id) === String(userId)) {
                matched++;

                console.log(
                    `[WS] Sending ${data.type} to ${client.user.username}`
                );

                client.send(JSON.stringify(data));
            }
        }
    });

    console.log(
        `[WS] Broadcast result: open=${open}, authenticated=${authenticated}, matched=${matched}`
    );
};
