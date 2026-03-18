✅ 1. Build Docker Image

docker-compose up --build

Run in your project folder: docker build -t webrtc-app .

✅ 2. Run Container (with your config)

docker run -p 8080:8080 webrtc-app --spring.application.name=realtime-media-service --server.port=8080 --logging.level.org.springframework.web.socket=DEBUG --spring.websocket.max-text-message-size=65536 --spring.websocket.max-binary-message-size=65536 --spring.thymeleaf.cache=false

✅ 3. Open in Browser
http://localhost:8080

✅ 4. Update WebSocket URL in frontend
Local:ws://localhost:8080/signaling