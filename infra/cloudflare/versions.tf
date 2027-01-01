terraform {
  required_version = ">= 1.11"

  required_providers {
    cloudflare = {
      source  = "cloudflare/cloudflare"
      version = "~> 5.30"
    }
  }

  # O estado fica num bucket privado do R2. Chaves pelas variaveis AWS_ACCESS_KEY_ID e AWS_SECRET_ACCESS_KEY;
  # o endereco da conta entra por -backend-config (veja o README).
  backend "s3" {
    bucket                      = "unbora-terraform"
    key                         = "cloudflare/terraform.tfstate"
    region                      = "auto"
    use_lockfile                = true
    use_path_style              = true
    skip_credentials_validation = true
    skip_metadata_api_check     = true
    skip_region_validation      = true
    skip_requesting_account_id  = true
    skip_s3_checksum            = true
  }
}

# Token pela variavel CLOUDFLARE_API_TOKEN, nunca num arquivo.
provider "cloudflare" {}
