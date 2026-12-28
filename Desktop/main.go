package main

import (
	"crypto/rand"
	_ "embed"
	"fmt"
	"net"
	"net/http"
	"os/exec"
	"runtime"
	"strings"
	"time"
)

//go:embed index.html
var page string

//go:embed icon.png
var icon []byte

func launch(s string) error {
	if runtime.GOOS == "windows" {
		switch s {
		case "calc":
			return exec.Command("calc.exe").Start()
		case "notes":
			return exec.Command("notepad.exe").Start()
		case "files":
			return exec.Command("explorer.exe").Start()
		default:
			if strings.HasPrefix(s, "http://127.0.0.1:") {
				return exec.Command("rundll32.exe", "url.dll,FileProtocolHandler", s).Start()
			}
		}
	} else if runtime.GOOS == "darwin" {
		switch s {
		case "calc":
			return exec.Command("open", "-a", "Calculator").Start()
		case "notes":
			return exec.Command("open", "-a", "TextEdit").Start()
		case "files":
			return exec.Command("open", "-a", "Finder").Start()
		default:
			if strings.HasPrefix(s, "http://127.0.0.1:") {
				return exec.Command("open", s).Start()
			}
		}
	}
	return fmt.Errorf("unsupported")
}
func main() {
	l, e := net.Listen("tcp4", "127.0.0.1:0")
	if e != nil {
		return
	}
	origin := "http://" + l.Addr().String()
	key := "/" + rand.Text() + "/"
	end := make(chan bool, 1)
	label := "Windows · " + runtime.GOARCH
	if runtime.GOOS == "darwin" {
		label = "MacBook · " + runtime.GOARCH
	}
	srv := http.Server{ReadHeaderTimeout: 5 * time.Second, Handler: http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Referrer-Policy", "no-referrer")
		w.Header().Set("Cache-Control", "no-store")
		w.Header().Set("X-Frame-Options", "DENY")
		if r.Host != l.Addr().String() || !strings.HasPrefix(r.URL.Path, key) {
			http.NotFound(w, r)
			return
		}
		action := strings.TrimPrefix(r.URL.Path, key)
		if action == "" && r.Method == "GET" {
			w.Header().Set("Content-Type", "text/html; charset=utf-8")
			fmt.Fprint(w, strings.ReplaceAll(page, "DEVICE_NAME", label))
			return
		}
		if action == "icon.png" {
			w.Header().Set("Content-Type", "image/png")
			w.Write(icon)
			return
		}
		if r.Method != "POST" || r.Header.Get("Origin") != origin || r.Header.Get("X-Dive") != "1" {
			http.Error(w, "denied", 403)
			return
		}
		switch action {
		case "quit":
			fmt.Fprint(w, "ok")
			select {
			case end <- true:
			default:
			}
		case "calc", "notes", "files":
			if launch(action) != nil {
				http.Error(w, "failed", 500)
			}
		default:
			http.NotFound(w, r)
		}
	})}
	go srv.Serve(l)
	if launch(origin+key) != nil {
		fmt.Println(origin + key)
	}
	select {
	case <-end:
		time.Sleep(time.Second)
	case <-time.After(8 * time.Hour):
	}
	srv.Close()
}
