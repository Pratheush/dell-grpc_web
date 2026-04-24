#### **OAuth2 Authorization Server (oauth_server)** → authenticates users, issues tokens.

#### **Client (stock_trading_client)** → web app with Thymeleaf + gRPC client, obtains tokens from the OAuth2 server, then calls the gRPC resource server.

#### **Resource Server (stock_trading_server)** → gRPC unary service, validates tokens, returns stock data.

### 🔹 Flow of Your System
1. Client (stock_trading_client)
    * User opens your client app (HTML/JS frontend).
    * Client redirects user to OAuth2 server (http://localhost:8082/oauth2/authorize) for login.

2. OAuth2 Server (oauth_server)
    * Shows custom login page (/login).
    * Authenticates user against PostgreSQL DB (oauth_user table).
    * Issues authorization code → client exchanges it for access token.

3. Resource Server (stock_trading_server)
    * A gRPC server (unary calls).
    * Protected by Spring Security → requires valid JWT access token.
    * Client sends token → server validates token (roles, scopes).
    * Server fetches stock data (select * from stocks where stock_symbol=?) and returns result.

4. Client (stock_trading_client)
    * Receives gRPC response (stock details).
    * Displays data in HTML page (styled with CSS/JS).


🔹 Why Each Piece is Needed
1. application.properties → configures DB, OAuth2 client, server port, logging.
2. SecurityConfig → defines how requests are secured, which endpoints are public, and how login works.
3. CustomUserDetailsService → integrates your DB users into Spring Security.
4. PasswordEncoder → ensures passwords are stored/checked securely.
5. TokenCustomizer → ensures JWT contains roles/authorities for resource server authorization.
6. Two Filter Chains → separates OAuth2 server endpoints from normal app endpoints.

### **Validate the flow end‑to‑end:**

1. Client → OAuth2 server (authorization_code flow).
2. Client gets token → attaches token to gRPC stub.
3. gRPC server validates token → returns stock data.
4. Client maps response → shows in stocks.html.
