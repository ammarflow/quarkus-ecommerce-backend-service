import axios from 'axios';
import jwt_decode from 'jwt-decode';

import React, { Component } from "react";
import { Routes, Route, Link, BrowserRouter } from "react-router-dom";

import AddProduct from './components/AddProduct';
import Cart from './components/Cart';
import Login from './components/Login';
import ProductList from './components/ProductList';
import OrderList from './components/OrderList';

import Context from "./Context";

export default class App extends Component {
  constructor(props) {
    super(props);
    this.state = {
      user: null,
      cart: {},
      products: []
    };
  }

  async componentDidMount() {
    let user = localStorage.getItem("user");
    let cart = localStorage.getItem("cart");

    const products = await axios.get('http://localhost:3001/products');
    const orders = await axios.get('http://localhost:3001/orders');
    user = user ? JSON.parse(user) : null;
    cart = cart? JSON.parse(cart) : {};

    this.setState({ user,  products: products.data, cart,  orders: orders.data });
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
    this.setState({ cart });
  };

  removeFromCart = cartItemId => {
    let cart = this.state.cart;
    delete cart[cartItemId];
    localStorage.setItem("cart", JSON.stringify(cart));
    this.setState({ cart });
  };

  clearCart = () => {
    let cart = {};
    localStorage.removeItem("cart");
    this.setState({ cart });
  };

  checkout = () => {
    if (!this.state.user) {
      this.routerRef.current.history.push("/login");
      return;
    }

    let cart =  this.state.cart
    const cartKeys = Object.keys(cart || {});
    let cartItems = cartKeys.map(key => cart[key])

    axios.post(
        `http://localhost:3001/checkout`,
        {  cartItems },
    )

    /** Old way of quantity update
    const products = this.state.products.map(p => {
      if (cart[p.name]) {
        p.stock = p.stock - cart[p.name].amount;

        axios.post(
          `http://localhost:3001/checkout`,
          { ...p },
        )
      }
      return p;
    });

    this.setState({ products });**/
    this.clearCart();
  };

  login = async (email, password) => {
      const res = await axios.post(
        'http://localhost:3001/login',
        { email, password },
      ).catch((res) => {
        return { status: 401, message: 'Unauthorized' }
      })

      if(res.status === 200) {
        const { email } = jwt_decode(res.data.access_token)
        const user = {
          email,
          token: res.data.access_token,
          accessLevel: res.data.user.access_level
        }

        this.setState({ user });
        localStorage.setItem("user", JSON.stringify(user));
        axios.defaults.headers.common['Authorization'] = `Bearer ${res.data.access_token}`;
        return true;
      } else {
        return false;
      }
    }

    logout = e => {
      e.preventDefault();
      this.setState({ user: null });
      localStorage.removeItem("user");
      axios.defaults.headers.common['Authorization'] = ``;
    };

    addProduct = (product, callback) => {
      let products = this.state.products.slice();
      products.push(product);
      this.setState({ products }, () => callback && callback());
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
                  this.setState({ showMenu: !this.state.showMenu });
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
                {this.state.user && this.state.user.accessLevel < 1 && (
                  <Link to="/add-product" className="navbar-item">
                    Add Product
                  </Link>
                )}
                <Link to="/cart" className="navbar-item">
                  Cart
                  <span
                    className="tag is-primary"
                    style={{ marginLeft: "5px" }}
                  >
                    { Object.keys(this.state.cart).length }
                  </span>
                </Link>
                {this.state.user && (
                  <Link to="/orders" className="navbar-item">
                    Orders
                  </Link>
                                )}
                {!this.state.user ? (
                  <Link to="/login" className="navbar-item">
                    Login
                  </Link>
                ) : (
                  <Link to="/" onClick={this.logout} className="navbar-item">
                    Logout
                  </Link>
                )}
              </div>
            </nav>
            <Routes>
              <Route exact path="/" element={<ProductList />} />
              <Route exact path="/login" element={<Login />} />
              <Route exact path="/cart" element={<Cart />} />
              <Route exact path="/add-product" element={<AddProduct />} />
              <Route exact path="/products" element={<ProductList />} />
              <Route exact path="/orders" element={<OrderList />} />
            </Routes>
          </div>
        </BrowserRouter>
      </Context.Provider>
    );
  }
}