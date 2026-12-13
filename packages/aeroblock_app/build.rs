fn main() {
    #[cfg(windows)]
    {
        let mut res = winresource::WindowsResource::new();
        res.set_icon("icons/icon.ico");

        let version = env!("CARGO_PKG_VERSION");
        res.set("CompanyName", "Official Knightly");
        res.set("ProductName", "AeroBlock");
        res.set("FileDescription", "AeroBlock");
        res.set("LegalCopyright", "© 2026 Official Knightly");
        res.set("OriginalFilename", "aeroblock_app.exe");
        res.set("InternalName", "aeroblock_app");
        res.set("FileVersion", version);
        res.set("ProductVersion", version);

        res.compile()
            .expect("failed to embed Windows icon resource");
    }
}
