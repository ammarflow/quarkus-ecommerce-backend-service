import {userService} from './components/UserService';

import axios from 'axios';

import React, {Component} from "react";
import {BrowserRouter, Link, Route, Routes} from "react-router-dom";

import AddProduct from './components/AddProduct';
import Cart from './components/Cart';
import ProductList from './components/ProductList';
import OrderList from './components/OrderList';
import Balance from './components/Balance';

import Context from "./Context";

export default class App extends Component {
    constructor(props) {
        super(props);
        this.state = {
            cart: {},
            products: []
        };
    }

    async componentDidMount() {
        let cart = localStorage.getItem("cart");
        cart = cart ? JSON.parse(cart) : {};

        // wait until Keycloak is initialized
        await userService.initKeycloak();
        console.log(`AppUser is ${userService.isAuthenticated() ? 'authenticated' : 'not authenticated'}`);

        if (userService.isAuthenticated()) {
            axios.defaults.headers.common['Authorization'] = `Bearer ${userService.getToken()}`
            const orderRequestResult = await axios.get('http://localhost:3001/orders');
            this.setState({orders: orderRequestResult.data});
        }

        const products = await axios.get('http://localhost:3001/products');
        const orders = userService.isAuthenticated() ? await axios.get('http://localhost:3001/orders') : {};
        const balance = (userService.isAuthenticated() && userService.hasRole("webshopadmin"))  ? await axios.get('http://localhost:3001/balance') : {};

        this.setState({products: products.data, cart, orders: orders.data, balance: balance.data});
    }

    addToCart = cartItem => {
        let cart = this.state.cart;
        if (cart[cartItem.id]) {
            cart[cartItem.id].amount += cartItem.amount;
        } else {
            cart[cartItem.id] = cartItem;
        }
        if (cart[cartItem.id].amount > cart[cartItem.id].product.stock) {
            cart[cartItem.id].amount = cart[cartItem.id].product.stock;
        }
        localStorage.setItem("cart", JSON.stringify(cart));
        this.setState({cart});
    };

    removeFromCart = cartItemId => {
        let cart = this.state.cart;
        delete cart[cartItemId];
        localStorage.setItem("cart", JSON.stringify(cart));
        this.setState({cart});
    };

    clearCart = () => {
        let cart = {};
        localStorage.removeItem("cart");
        this.setState({cart});
    };

    checkout = () => {
        if(!userService.isAuthenticated()) {
            userService.login();
            return;
        }

        let cart = this.state.cart
        const cartKeys = Object.keys(cart || {});
        let cartItems = cartKeys.map(key => cart[key])

        axios.post(
            `http://localhost:3001/checkout`,
            {cartItems},
        )

        this.clearCart();
    };

    logout = e => {
        e.preventDefault();
        this.setState({user: null});
        this.setState({orders: null});
        localStorage.removeItem("user");
        axios.defaults.headers.common['Authorization'] = ``;
    };

    addProduct = (product, callback) => {
        let products = this.state.products.slice();
        products.push(product);
        this.setState({products}, () => callback && callback());
    };

    render() {
        return (
            <Context.Provider
                value={{
                    ...this.state,
                    removeFromCart: this.removeFromCart,
                    addToCart: this.addToCart,
                    login: this.login,
                    addProduct: this.addProduct,
                    clearCart: this.clearCart,
                    checkout: this.checkout
                }}
            >
                <BrowserRouter>
                    <div className="App">
                        <nav
                            className="navbar container"
                            role="navigation"
                            aria-label="main navigation"
                        >
                            <div className="navbar-brand">
                                <b className="navbar-item is-size-4 ">ecommerce</b>
                                <label
                                    role="button"
                                    className="navbar-burger burger"
                                    aria-label="menu"
                                    aria-expanded="false"
                                    data-target="navbarBasicExample"
                                    onClick={e => {
                                        e.preventDefault();
                                        this.setState({showMenu: !this.state.showMenu});
                                    }}
                                >
                                    <span aria-hidden="true"></span>
                                    <span aria-hidden="true"></span>
                                    <span aria-hidden="true"></span>
                                </label>
                            </div>
                            <div className={`navbar-menu ${
                                this.state.showMenu ? "is-active" : ""
                            }`}>
                                <Link to="/products" className="navbar-item">
                                    Products
                                </Link>
                                {userService.isAuthenticated() && userService.hasRole('webshopadmin')  && (
                                    <Link to="/add-product" className="navbar-item">
                                        Add Product
                                    </Link>
                                )}
                                {userService.isAuthenticated() && userService.hasRole('webshopadmin')  && (
                                    <Link to="/balance" className="navbar-item">
                                    Balance
                                    </Link>
                                )}
                                <Link to="/cart" className="navbar-item">
                                    Cart
                                    <span
                                        className="tag is-primary"
                                        style={{marginLeft: "5px"}}
                                    >
                    {Object.keys(this.state.cart).length}
                  </span>
                                </Link>
                                {userService.isAuthenticated() && (
                                    <Link to="/orders" className="navbar-item">
                                        Orders
                                    </Link>)}
                                {!userService.isAuthenticated() ? (
                                    <Link to="/" onClick={() => userService.login()} className="navbar-item">
                                        Login
                                    </Link>
                                ) : (
                                    <Link to="/" onClick={() => userService.logout()} className="navbar-item">
                                        Logout
                                    </Link>
                                )}
                            </div>
                        </nav>
                        <Routes>
                            <Route exact path="/" element={<ProductList/>}/>
                            <Route exact path="/cart" element={<Cart/>}/>
                            <Route exact path="/add-product" element={<AddProduct/>}/>
                            <Route exact path="/balance" element={<Balance/>}/>
                            <Route exact path="/products" element={<ProductList/>}/>
                            <Route exact path="/orders" element={<OrderList/>}/>
                        </Routes>
                    </div>
                </BrowserRouter>
            </Context.Provider>
        );
    }
}