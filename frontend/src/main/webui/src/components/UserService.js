import Keycloak from 'keycloak-js';

class KeycloakService {
    #keycloak;

    /**
     * Returns the Keycloak instance. This function will make sure that the Keycloak instance is only initialized _once_
     */
    async initKeycloak() {
        if (this.#keycloak) {
            return this.#keycloak;
        }

        this.#keycloak = new Keycloak({
            url: 'http://localhost:18180/',
            realm: 'dako',
            clientId: 'frontend-client'
        });
        try {
            await  this.#keycloak.init({
                onLoad: 'check-sso'
                // silentCheckSsoRedirectUri: `http://localhost:8080/`,
            }).then((auth) => {
                    console.log(`User is ${auth ? 'authenticated' : 'not authenticated'}`);
                    if (auth) {
                        userService.updateToken();
                    }
                }
            );
            console.log('KeycloakService initialized successfully.');
        } catch (error) {
            console.error('Failed to initialize adapter:', error);
        }

        return this.#keycloak;
    }

    login() {
        this.#keycloak.login({
            redirectUri: 'http://localhost:8080/'
        });
    }

    logout() {
        this.#keycloak.logout({
            redirectUri: 'http://localhost:8080/'
        });
    }

    updateToken(callback) {
        this.#keycloak.updateToken(5).then(callback).catch(() => this.login());
    }

    getToken() {
        return this.#keycloak?.token;
    }

    getUsername() {
        return this.#keycloak.idTokenParsed?.upn;
    }

    isAuthenticated() {
        return !!this.getToken();
    }

    hasRole(role) {
        return this.getRoles().includes(role);
    }

    getRoles() {
        return this.#keycloak.realmAccess.roles
        //return this.#keycloak.idTokenParsed?.upn;
    }
}

export const userService = new KeycloakService();
export const getToken = () => userService.getToken();
export const updateToken = (callback) => userService.updateToken(callback);

const UserService = {
    userService,
    getToken,
    updateToken
}
export default UserService;